/*
 * Copyright (C) 2026 MyLibreLab
 * Based on MyOpenLab by Carmelo Salafia www.myopenlab.de
 * Copyright (C) 2004 Carmelo Salafia cswi@gmx.de
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 *
 */

package com.github.mylibrelab;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.github.mylibrelab.analysis.DiagramDiffEngine;
import com.github.mylibrelab.benchmark.PerformanceBenchmark;
import com.github.mylibrelab.instrument.IndustrialProtocols;
import com.github.mylibrelab.mcp.McpBridgeServer;
import com.github.mylibrelab.model.DiagramDocument;
import com.github.mylibrelab.project.ProjectTemplates;
import com.github.mylibrelab.web.WebFrontPanelServer;

class P3WebMcpIndustrialTest {

    @Test
    void webFrontPanelServesHtmlApiControlAndPlotPng(@TempDir final Path tmp) throws Exception {
        ProjectTemplates.ScaffoldResult proj = ProjectTemplates.createProject(
                tmp.resolve("webdemo"), "WebDemo", ProjectTemplates.TemplateKind.DAQ_LOGGER);
        DiagramDocument doc = DiagramDiffEngine.loadDiagram(proj.mainJson());

        try (WebFrontPanelServer srv = new WebFrontPanelServer(0, null, doc)) {
            srv.start();
            HttpClient client = HttpClient.newHttpClient();

            HttpResponse<String> html = client.send(
                    HttpRequest.newBuilder(URI.create(srv.getUrl())).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, html.statusCode());
            assertTrue(html.body().contains("Live Web Front Panel"));

            HttpResponse<String> health = client.send(
                    HttpRequest.newBuilder(URI.create(srv.getUrl() + "api/v1/health")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, health.statusCode());
            assertEquals("ok", new JSONObject(health.body()).getString("status"));

            HttpResponse<String> post = client.send(
                    HttpRequest.newBuilder(URI.create(srv.getUrl() + "api/v1/control"))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"gain\",\"value\":2.5}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, post.statusCode());
            assertTrue(new JSONObject(post.body()).getBoolean("ok"));
            assertEquals(2.5, ((Number) srv.getControls().get("gain")).doubleValue(), 1e-9);

            HttpResponse<byte[]> png = client.send(
                    HttpRequest.newBuilder(URI.create(srv.getUrl() + "api/v1/plot.png")).GET().build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            assertEquals(200, png.statusCode());
            assertTrue(png.body().length > 1000);
            assertEquals((byte) 0x89, png.body()[0]);
            assertEquals((byte) 'P', png.body()[1]);
        }
    }

    @Test
    void mcpBridgeInitializeListAndCallTools(@TempDir final Path tmp) {
        JSONObject init = McpBridgeServer.handleMessage(new JSONObject()
                .put("jsonrpc", "2.0").put("id", 1).put("method", "initialize"));
        assertEquals("mylibrelab-mcp", init.getJSONObject("result").getJSONObject("serverInfo").getString("name"));

        JSONObject list = McpBridgeServer.handleMessage(new JSONObject()
                .put("jsonrpc", "2.0").put("id", 2).put("method", "tools/list"));
        assertEquals(5, list.getJSONObject("result").getJSONArray("tools").length());

        JSONObject create = McpBridgeServer.handleMessage(new JSONObject()
                .put("jsonrpc", "2.0").put("id", 3).put("method", "tools/call")
                .put("params", new JSONObject()
                        .put("name", "mylibrelab_create_template")
                        .put("arguments", new JSONObject()
                                .put("targetDir", tmp.resolve("mcp-proj").toString())
                                .put("projectName", "McpBench")
                                .put("templateKind", "SCPI_TEST_BENCH"))));
        String createdText = create.getJSONObject("result").getJSONArray("content").getJSONObject(0).getString("text");
        JSONObject created = new JSONObject(createdText);

        JSONObject analyze = McpBridgeServer.handleMessage(new JSONObject()
                .put("jsonrpc", "2.0").put("id", 4).put("method", "tools/call")
                .put("params", new JSONObject()
                        .put("name", "mylibrelab_analyze")
                        .put("arguments", new JSONObject().put("path", created.getString("mainJson")))));
        assertFalse(analyze.getJSONObject("result").getBoolean("isError"));

        JSONObject bench = McpBridgeServer.handleMessage(new JSONObject()
                .put("jsonrpc", "2.0").put("id", 5).put("method", "tools/call")
                .put("params", new JSONObject()
                        .put("name", "mylibrelab_benchmark")
                        .put("arguments", new JSONObject().put("samples", 16384))));
        String benchText = bench.getJSONObject("result").getJSONArray("content").getJSONObject(0).getString("text");
        assertTrue(new JSONObject(benchText).getDouble("butterworthMegaSamplesPerSec") > 0.0);
    }

    @Test
    void industrialCodecsCanUsbtmcOpcUaAndBenchmark() {
        byte[] payload = {0x11, 0x22, 0x33, 0x44};
        IndustrialProtocols.CanFrame f = new IndustrialProtocols.CanFrame(0x123, false, payload);
        byte[] raw = f.encodeSocketCan();
        assertEquals(16, raw.length);
        IndustrialProtocols.CanFrame dec = IndustrialProtocols.CanFrame.decodeSocketCan(raw);
        assertEquals(f, dec);
        assertEquals("t123411223344", f.toSlcan());

        byte[] scpi = "*IDN?\n".getBytes(StandardCharsets.UTF_8);
        byte[] tmc = IndustrialProtocols.encodeUsbtmcDevDepMsgOut(1, scpi, true);
        assertEquals(0, tmc.length % 4);
        assertEquals(scpi.length, IndustrialProtocols.decodeUsbtmcPayloadLength(tmc));

        IndustrialProtocols.OpcUaNodeId node = IndustrialProtocols.OpcUaNodeId.parse("ns=2;s=ReactorTemp");
        assertEquals(2, node.namespaceIndex());
        assertEquals('s', node.identifierType());
        assertEquals("ReactorTemp", node.identifier());
        assertEquals("ns=2;s=ReactorTemp", node.format());

        byte[] hel = IndustrialProtocols.buildOpcUaHello("opc.tcp://127.0.0.1:4840");
        assertArrayEquals(new byte[] {'H', 'E', 'L', 'F'}, new byte[] {hel[0], hel[1], hel[2], hel[3]});

        PerformanceBenchmark.BenchmarkReport rep = PerformanceBenchmark.run(32_768);
        assertTrue(rep.butterworthMegaSamplesPerSec() > 0.0);
        assertTrue(rep.ringQueueMopsPerSec() > 0.0);
    }
}
