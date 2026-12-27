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

package com.github.mylibrelab.python;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Persistent, low-latency Python 3 co-execution bridge speaking newline-delimited JSON-RPC over
 * stdin/stdout.
 *
 * <p>
 * Keeps a warm Python worker process alive across calls (sub-millisecond warm latency) so
 * MyLibreLab diagrams can invoke NumPy, SciPy, PyTorch, pandas, or arbitrary Python functions
 * directly without spawning a fresh interpreter on every tick.
 */
public final class PythonBridge implements AutoCloseable {

    private static final String KEY_OK = "ok";
    private static final String KEY_VALUE = "value";
    private static final String KEY_ERROR = "error";
    private static final String KEY_ARGS = "args";

    private static final String WORKER_SCRIPT = String.join("\n",
            "import json, math, sys",
            "ns = {'math': math}",
            "def _conv(v):",
            "    if hasattr(v, 'tolist'): return v.tolist()",
            "    if isinstance(v, (list, tuple)): return [_conv(x) for x in v]",
            "    if isinstance(v, dict): return {str(k): _conv(val) for k, val in v.items()}",
            "    if isinstance(v, (int, float, str, bool)) or v is None: return v",
            "    return str(v)",
            "for line in sys.stdin:",
            "    line = line.strip()",
            "    if not line: continue",
            "    try:",
            "        req = json.loads(line)",
            "        mode = req.get('mode', 'eval')",
            "        if mode == 'eval':",
            "            loc = dict(ns)",
            "            loc.update(req.get('inputs', {}))",
            "            res = eval(req['expr'], loc)",
            "        elif mode == 'call':",
            "            loc = dict(ns)",
            "            exec(req['code'], loc)",
            "            fn = loc[req['fn']]",
            "            res = fn(*req.get('args', []))",
            "        else:",
            "            raise ValueError('Unknown mode: ' + str(mode))",
            "        sys.stdout.write(json.dumps({'ok': True, 'value': _conv(res)}) + '\\n')",
            "    except Exception as exc:",
            "        sys.stdout.write(json.dumps({'ok': False, 'error': type(exc).__name__ + ': ' + str(exc)}) + '\\n')",
            "    sys.stdout.flush()");

    private final String pythonExecutable;
    private Process process;
    private BufferedWriter writer;
    private BufferedReader reader;

    public record PythonResult(boolean ok, Object value, String error, double elapsedMs) {
        public double asDouble(final double defaultValue) {
            return value instanceof Number n ? n.doubleValue() : defaultValue;
        }

        public double[] asDoubleArray() {
            if (!(value instanceof List<?> list)) {
                return new double[0];
            }
            double[] arr = new double[list.size()];
            for (int i = 0; i < list.size(); i++) {
                Object item = list.get(i);
                arr[i] = item instanceof Number n ? n.doubleValue() : Double.NaN;
            }
            return arr;
        }
    }

    public PythonBridge() throws IOException {
        this(detectPythonExecutable());
    }

    public PythonBridge(final String pythonExecutable) throws IOException {
        if (pythonExecutable == null || pythonExecutable.isBlank()) {
            throw new IOException("No Python 3 executable found on PATH");
        }
        this.pythonExecutable = pythonExecutable;
        startProcess();
    }

    public static String detectPythonExecutable() {
        for (String candidate : new String[] {"python3", "python"}) {
            try {
                Process p = new ProcessBuilder(candidate, "--version")
                        .redirectErrorStream(true)
                        .start();
                boolean finished = p.waitFor(3, TimeUnit.SECONDS);
                if (finished && p.exitValue() == 0) {
                    return candidate;
                }
                p.destroyForcibly();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } catch (IOException ignored) {
                // Try next Python executable candidate
            }
        }
        return null;
    }

    public static boolean isAvailable() {
        return detectPythonExecutable() != null;
    }

    public synchronized PythonResult evalExpression(final String expression, final Map<String, Object> inputs)
            throws IOException {
        ensureAlive();
        JSONObject req = new JSONObject();
        req.put("mode", "eval");
        req.put("expr", expression);
        JSONObject inObj = new JSONObject();
        if (inputs != null) {
            for (Map.Entry<String, Object> e : inputs.entrySet()) {
                inObj.put(e.getKey(), toJsonValue(e.getValue()));
            }
        }
        req.put("inputs", inObj);
        return sendRequest(req);
    }

    public synchronized PythonResult callFunction(final String code, final String functionName,
            final List<Object> args) throws IOException {
        ensureAlive();
        JSONObject req = new JSONObject();
        req.put("mode", "call");
        req.put("code", code);
        req.put("fn", functionName);
        JSONArray argArr = new JSONArray();
        if (args != null) {
            for (Object a : args) {
                argArr.put(toJsonValue(a));
            }
        }
        req.put(KEY_ARGS, argArr);
        return sendRequest(req);
    }

    private PythonResult sendRequest(final JSONObject req) throws IOException {
        long start = System.nanoTime();
        writer.write(req.toString());
        writer.newLine();
        writer.flush();
        String line = reader.readLine();
        double elapsedMs = (System.nanoTime() - start) / 1_000_000.0;
        if (line == null) {
            throw new IOException("Python worker process terminated unexpectedly");
        }
        JSONObject resp = new JSONObject(line);
        boolean ok = resp.optBoolean(KEY_OK, false);
        if (!ok) {
            return new PythonResult(false, null, resp.optString(KEY_ERROR, "Unknown Python error"), elapsedMs);
        }
        Object raw = resp.has(KEY_VALUE) && !resp.isNull(KEY_VALUE) ? fromJsonValue(resp.get(KEY_VALUE)) : null;
        return new PythonResult(true, raw, "", elapsedMs);
    }

    private void ensureAlive() throws IOException {
        if (process == null || !process.isAlive()) {
            startProcess();
        }
    }

    private void startProcess() throws IOException {
        ProcessBuilder pb = new ProcessBuilder(pythonExecutable, "-u", "-c", WORKER_SCRIPT);
        pb.redirectErrorStream(false);
        this.process = pb.start();
        this.writer = new BufferedWriter(new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8));
        this.reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
    }

    private static Object toJsonValue(final Object v) {
        if (v instanceof double[] arr) {
            JSONArray ja = new JSONArray();
            for (double d : arr) {
                ja.put(d);
            }
            return ja;
        }
        if (v instanceof int[] arr) {
            JSONArray ja = new JSONArray();
            for (int i : arr) {
                ja.put(i);
            }
            return ja;
        }
        return v;
    }

    private static Object fromJsonValue(final Object v) {
        if (v instanceof JSONArray ja) {
            List<Object> list = new ArrayList<>(ja.length());
            for (int i = 0; i < ja.length(); i++) {
                list.add(fromJsonValue(ja.get(i)));
            }
            return list;
        }
        if (v instanceof JSONObject jo) {
            return jo.toMap();
        }
        return v;
    }

    @Override
    public synchronized void close() {
        if (process != null) {
            process.destroy();
            try {
                if (!process.waitFor(2, TimeUnit.SECONDS)) {
                    process.destroyForcibly();
                }
            } catch (InterruptedException ex) {
                process.destroyForcibly();
                Thread.currentThread().interrupt();
            }
            process = null;
        }
    }
}
