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

package com.github.mylibrelab.web;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

import javax.imageio.ImageIO;

import org.json.JSONArray;
import org.json.JSONObject;

import com.github.mylibrelab.analysis.DiagramAnalyzer;
import com.github.mylibrelab.analysis.DiagramDiffEngine;
import com.github.mylibrelab.model.DiagramDocument;
import com.github.mylibrelab.ui.plot.ScientificPlotPanel;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import VisualLogic.Basis;
import VisualLogic.Version;

/**
 * Built-in zero-dependency live Web Front-Panel Server ({@code http://127.0.0.1:<port>/}) exposing
 * a browser-accessible Front Panel dashboard, live JSON state/analysis APIs, control write
 * endpoint, and high-DPI {@link ScientificPlotPanel} PNG snapshots.
 */
public final class WebFrontPanelServer implements AutoCloseable {

    private static final String HEADER_CONTENT_TYPE = "Content-Type";
    private static final String MIME_JSON = "application/json; charset=utf-8";
    private static final String MIME_HTML = "text/html; charset=utf-8";
    private static final String MIME_PNG = "image/png";
    private static final String KEY_RUNNING = "running";
    private static final String KEY_CIRCUIT_ELEMENTS = "circuitElements";
    private static final String KEY_FRONT_ELEMENTS = "frontElements";
    private static final String KEY_VALUE = "value";

    private final HttpServer server;
    private final Supplier<Basis> basisSupplier;
    private final DiagramDocument staticDocument;
    private final Map<String, Object> controls = new ConcurrentHashMap<>();

    public WebFrontPanelServer(final int port, final Supplier<Basis> basisSupplier,
            final DiagramDocument staticDocument) throws IOException {
        this.basisSupplier = basisSupplier;
        this.staticDocument = staticDocument;
        this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        this.server.setExecutor(Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "mylibrelab-webpanel");
            t.setDaemon(true);
            return t;
        }));
        registerRoutes();
    }

    public void start() {
        server.start();
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    public String getUrl() {
        return "http://127.0.0.1:" + getPort() + "/";
    }

    public Map<String, Object> getControls() {
        return Map.copyOf(controls);
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private void registerRoutes() {
        server.createContext("/", this::handleIndex);
        server.createContext("/api/v1/health", this::handleHealth);
        server.createContext("/api/v1/state", this::handleState);
        server.createContext("/api/v1/analyze", this::handleAnalyze);
        server.createContext("/api/v1/control", this::handleControl);
        server.createContext("/api/v1/plot.png", this::handlePlotPng);
    }

    private void handleIndex(final HttpExchange ex) throws IOException {
        String html = "<!doctype html>\n<html><head><meta charset='utf-8'>"
                + "<title>MyLibreLab Live Web Front Panel</title>"
                + "<style>body{font-family:Segoe UI,system-ui,sans-serif;background:#0f172a;color:#e2e8f0;margin:0;padding:24px;}"
                + ".card{background:#1e293b;border-radius:10px;padding:16px;margin-bottom:16px;}"
                + "button{background:#0c7a6b;color:#fff;border:none;padding:8px 14px;border-radius:6px;cursor:pointer;margin-right:8px;}"
                + "input{padding:6px 10px;border-radius:6px;border:1px solid #475569;background:#0f172a;color:#e2e8f0;}"
                + "img{max-width:100%;border-radius:8px;background:#fff;}"
                + "pre{background:#020617;padding:12px;border-radius:8px;overflow:auto;}</style></head>\n"
                + "<body><h1>MyLibreLab " + Version.strApplicationVersion + " Live Web Front Panel</h1>\n"
                + "<div class='card'><button id='btn-refresh' onclick='refreshAll()'>Refresh Telemetry</button>"
                + "<input id='ctrl-name' value='setpoint' /> <input id='ctrl-val' value='42.5' />"
                + "<button id='btn-send' onclick='sendControl()'>Set Control</button>"
                + "<span id='status'>connecting...</span></div>\n"
                + "<div class='card'><h2>Live Scientific Plot</h2>"
                + "<img id='plot-img' src='/api/v1/plot.png' alt='Scientific Plot'/></div>\n"
                + "<div class='card'><h2>VM State &amp; Static Analysis</h2><pre id='state-json'></pre></div>\n"
                + "<script>\n"
                + "async function refreshAll(){\n"
                + "  const [h,s,a]=await Promise.all([fetch('/api/v1/health').then(r=>r.json()),"
                + "    fetch('/api/v1/state').then(r=>r.json()),fetch('/api/v1/analyze').then(r=>r.json())]);\n"
                + "  document.getElementById('status').textContent='OK v'+h.version+' | nodes='+a.totalNodes+' wires='+a.totalWires;\n"
                + "  document.getElementById('state-json').textContent=JSON.stringify({health:h,state:s,analysis:a},null,2);\n"
                + "  document.getElementById('plot-img').src='/api/v1/plot.png?t='+Date.now();\n"
                + "}\n"
                + "async function sendControl(){\n"
                + "  const name=document.getElementById('ctrl-name').value;\n"
                + "  const value=document.getElementById('ctrl-val').value;\n"
                + "  await fetch('/api/v1/control',{method:'POST',headers:{'Content-Type':'application/json'},"
                + "    body:JSON.stringify({name,value})});\n"
                + "  refreshAll();\n"
                + "}\n"
                + "refreshAll();\n"
                + "</script></body></html>";
        sendBytes(ex, 200, MIME_HTML, html.getBytes(StandardCharsets.UTF_8));
    }

    private void handleHealth(final HttpExchange ex) throws IOException {
        JSONObject obj = new JSONObject();
        obj.put("status", "ok");
        obj.put("version", Version.strApplicationVersion);
        Basis basis = basisSupplier == null ? null : basisSupplier.get();
        obj.put("vm", basis != null && basis.fileName != null ? basis.fileName : "headless");
        obj.put(KEY_RUNNING, basis != null && basis.isRunning());
        sendBytes(ex, 200, MIME_JSON, obj.toString(2).getBytes(StandardCharsets.UTF_8));
    }

    private void handleState(final HttpExchange ex) throws IOException {
        JSONObject obj = new JSONObject();
        Basis basis = basisSupplier == null ? null : basisSupplier.get();
        if (basis != null) {
            obj.put("mode", "live-basis");
            obj.put(KEY_RUNNING, basis.isRunning());
            obj.put(KEY_CIRCUIT_ELEMENTS, basis.getCircuitBasis().getElementCount());
            obj.put(KEY_FRONT_ELEMENTS, basis.getFrontBasis().getElementCount());
            JSONArray probes = new JSONArray();
            basis.getDebugSession().getAllProbeReadings().forEach(pr -> {
                JSONObject p = new JSONObject();
                p.put("wire", pr.wireKey().toString());
                p.put("type", pr.typeName());
                p.put(KEY_VALUE, pr.formattedValue());
                p.put("updates", pr.updateCount());
                probes.put(p);
            });
            obj.put("probes", probes);
        } else if (staticDocument != null) {
            obj.put("mode", "static-document");
            obj.put(KEY_RUNNING, false);
            obj.put(KEY_CIRCUIT_ELEMENTS, staticDocument.circuit().nodes().size());
            obj.put(KEY_FRONT_ELEMENTS, staticDocument.front().nodes().size());
        } else {
            obj.put("mode", "idle");
            obj.put(KEY_RUNNING, false);
            obj.put(KEY_CIRCUIT_ELEMENTS, 0);
            obj.put(KEY_FRONT_ELEMENTS, 0);
        }
        obj.put("controls", new JSONObject(controls));
        sendBytes(ex, 200, MIME_JSON, obj.toString(2).getBytes(StandardCharsets.UTF_8));
    }

    private void handleAnalyze(final HttpExchange ex) throws IOException {
        Basis basis = basisSupplier == null ? null : basisSupplier.get();
        String json;
        if (basis != null && basis.fileName != null && Files.isRegularFile(Path.of(basis.fileName))) {
            json = DiagramAnalyzer.analyze(DiagramDiffEngine.loadDiagram(Path.of(basis.fileName))).toJson();
        } else if (staticDocument != null) {
            json = DiagramAnalyzer.analyze(staticDocument).toJson();
        } else {
            json = "{\"totalNodes\":0,\"totalWires\":0,\"cycleCount\":0,\"errors\":0,\"warnings\":0,\"info\":0,\"findings\":[]}";
        }
        sendBytes(ex, 200, MIME_JSON, json.getBytes(StandardCharsets.UTF_8));
    }

    private void handleControl(final HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendBytes(ex, 405, MIME_JSON, "{\"error\":\"POST required\"}".getBytes(StandardCharsets.UTF_8));
            return;
        }
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        JSONObject req = new JSONObject(body.isBlank() ? "{}" : body);
        String name = req.optString("name", "").trim();
        if (name.isEmpty()) {
            sendBytes(ex, 400, MIME_JSON, "{\"error\":\"missing name\"}".getBytes(StandardCharsets.UTF_8));
            return;
        }
        Object val = req.opt(KEY_VALUE);
        controls.put(name, val == null ? "" : val);
        JSONObject resp = new JSONObject();
        resp.put("ok", true);
        resp.put("name", name);
        resp.put(KEY_VALUE, controls.get(name));
        sendBytes(ex, 200, MIME_JSON, resp.toString(2).getBytes(StandardCharsets.UTF_8));
    }

    private void handlePlotPng(final HttpExchange ex) throws IOException {
        ScientificPlotPanel plot = new ScientificPlotPanel();
        plot.setAxisLabels("Time [ms]", "Voltage [V]");
        int n = 250;
        double[] x = new double[n];
        double[] y = new double[n];
        double phase = controls.size() * 0.4;
        for (int i = 0; i < n; i++) {
            x[i] = i * 0.08;
            y[i] = 2.0 * Math.sin(2.0 * Math.PI * 0.2 * x[i] + phase) * Math.exp(-0.05 * x[i]);
        }
        plot.addTrace("Live Channel", x, y);
        plot.setCursorFractions(0.20, 0.70);
        BufferedImage img = new BufferedImage(760, 380, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        try {
            plot.setSize(760, 380);
            plot.paint(g2);
        } finally {
            g2.dispose();
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        sendBytes(ex, 200, MIME_PNG, baos.toByteArray());
    }

    private static void sendBytes(final HttpExchange ex, final int status,
            final String contentType, final byte[] bytes) throws IOException {
        ex.getResponseHeaders().set(HEADER_CONTENT_TYPE, contentType);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    public static String describeStatus(final WebFrontPanelServer srv) {
        return String.format(Locale.ROOT, "Serving Live Web Front Panel at %s", srv.getUrl());
    }
}
