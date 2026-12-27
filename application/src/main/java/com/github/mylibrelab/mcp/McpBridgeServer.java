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

package com.github.mylibrelab.mcp;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;

import com.github.mylibrelab.analysis.DiagramAnalyzer;
import com.github.mylibrelab.analysis.DiagramDiffEngine;
import com.github.mylibrelab.benchmark.PerformanceBenchmark;
import com.github.mylibrelab.model.DiagramConverter;
import com.github.mylibrelab.project.ProjectTemplates;

import VisualLogic.Version;

/**
 * First-party JSON-RPC 2.0 / Model Context Protocol (MCP) stdio bridge ({@code --mcp}) exposing
 * deterministic diagram analysis, diff, conversion, template scaffolding, and runtime benchmarks
 * to scripts and AI engineering agents without relying on fragile OS accessibility trees.
 */
public final class McpBridgeServer {

    private static final String KEY_JSONRPC = "jsonrpc";
    private static final String KEY_RESULT = "result";
    private static final String KEY_ID = "id";
    private static final String KEY_NAME = "name";
    private static final String KEY_DESC = "description";
    private static final String KEY_TYPE = "type";

    private McpBridgeServer() {}

    public static void serveStdio(final InputStream in, final OutputStream out) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        PrintWriter writer = new PrintWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8), true);
        String line;
        while ((line = reader.readLine()) != null) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            JSONObject resp = handleMessage(new JSONObject(trimmed));
            if (resp != null) {
                writer.println(resp.toString());
            }
        }
    }

    public static JSONObject handleMessage(final JSONObject req) {
        String method = req.optString("method", "");
        Object id = req.opt(KEY_ID);
        if ("notifications/initialized".equals(method) || id == null) {
            return null;
        }
        try {
            if ("initialize".equals(method)) {
                return buildOk(id, buildInitializeResult());
            }
            if ("tools/list".equals(method)) {
                return buildOk(id, buildToolsList());
            }
            if ("tools/call".equals(method)) {
                return buildOk(id, dispatchTool(req.optJSONObject("params")));
            }
            return buildError(id, -32601, "Method not found: " + method);
        } catch (Exception ex) {
            return buildError(id, -32000, ex.getMessage() == null ? ex.toString() : ex.getMessage());
        }
    }

    private static JSONObject buildInitializeResult() {
        JSONObject info = new JSONObject();
        info.put(KEY_NAME, "mylibrelab-mcp");
        info.put("version", Version.strApplicationVersion);
        JSONObject caps = new JSONObject();
        caps.put("tools", new JSONObject());
        JSONObject res = new JSONObject();
        res.put("protocolVersion", "2024-11-05");
        res.put("serverInfo", info);
        res.put("capabilities", caps);
        return res;
    }

    private static JSONObject buildToolsList() {
        JSONArray tools = new JSONArray();
        tools.put(toolSpec("mylibrelab_analyze", "Analyze a .vlogic or .vlogic.json diagram for cycles and issues"));
        tools.put(toolSpec("mylibrelab_diff", "Semantically diff two .vlogic or .vlogic.json diagrams"));
        tools.put(toolSpec("mylibrelab_convert", "Convert losslessly between .vlogic and .vlogic.json"));
        tools.put(toolSpec("mylibrelab_create_template", "Scaffold a production MyLibreLab project template"));
        tools.put(toolSpec("mylibrelab_benchmark", "Run DSP Butterworth, Welch PSD, and RingQueue benchmarks"));
        return new JSONObject().put("tools", tools);
    }

    private static JSONObject toolSpec(final String name, final String description) {
        JSONObject schema = new JSONObject();
        schema.put(KEY_TYPE, "object");
        schema.put("properties", new JSONObject());
        return new JSONObject()
                .put(KEY_NAME, name)
                .put(KEY_DESC, description)
                .put("inputSchema", schema);
    }

    private static JSONObject dispatchTool(final JSONObject params) throws IOException {
        String tool = params == null ? "" : params.optString(KEY_NAME, "");
        JSONObject args = params != null && params.has("arguments")
                ? params.getJSONObject("arguments")
                : new JSONObject();
        String payload = executeTool(tool, args);
        JSONArray content = new JSONArray();
        content.put(new JSONObject().put(KEY_TYPE, "text").put("text", payload));
        return new JSONObject().put("content", content).put("isError", false);
    }

    private static String executeTool(final String tool, final JSONObject args) throws IOException {
        if ("mylibrelab_analyze".equals(tool)) {
            Path p = Path.of(args.getString("path"));
            return DiagramAnalyzer.analyze(DiagramDiffEngine.loadDiagram(p)).toJson();
        }
        if ("mylibrelab_diff".equals(tool)) {
            Path a = Path.of(args.getString("basePath"));
            Path b = Path.of(args.getString("targetPath"));
            return DiagramDiffEngine.diff(a, b).toJson();
        }
        if ("mylibrelab_convert".equals(tool)) {
            Path in = Path.of(args.getString("inputPath"));
            Path out = Path.of(args.getString("outputPath"));
            DiagramConverter.convert(in, out);
            return new JSONObject().put("converted", out.toString()).toString();
        }
        if ("mylibrelab_create_template".equals(tool)) {
            Path dir = Path.of(args.getString("targetDir"));
            String projectName = args.optString("projectName", "McpProject");
            String kindStr = args.optString("templateKind", "STATE_MACHINE").toUpperCase(Locale.ROOT);
            ProjectTemplates.TemplateKind kind = ProjectTemplates.TemplateKind.valueOf(kindStr);
            ProjectTemplates.ScaffoldResult res = ProjectTemplates.createProject(dir, projectName, kind);
            return new JSONObject()
                    .put("projectDir", res.projectDir().toString())
                    .put("mainVm", res.mainVm().toString())
                    .put("mainJson", res.mainJson().toString())
                    .toString();
        }
        if ("mylibrelab_benchmark".equals(tool)) {
            int samples = args.optInt("samples", 100_000);
            return PerformanceBenchmark.run(samples).toJson();
        }
        throw new IllegalArgumentException("Unknown MCP tool: " + tool);
    }

    private static JSONObject buildOk(final Object id, final JSONObject result) {
        return new JSONObject()
                .put(KEY_JSONRPC, "2.0")
                .put(KEY_ID, id)
                .put(KEY_RESULT, result);
    }

    private static JSONObject buildError(final Object id, final int code, final String message) {
        return new JSONObject()
                .put(KEY_JSONRPC, "2.0")
                .put(KEY_ID, id)
                .put("error", new JSONObject().put("code", code).put("message", message));
    }
}
