/*
 * Copyright (C) 2020 MyLibreLab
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

package com.github.mylibrelab.board;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import org.json.JSONObject;

/**
 * A connection to PyVSM 0.1, which knows the machines CHC-102WR and CHA-102WR only and doesn't
 * describe its signals.
 */
final class LegacyConnection implements BoardConnection {

    private static final int TIMEOUT = 10_000;

    private final LinkConnection.JsonLines lines;
    private final BoardDescription description;

    LegacyConnection(final String host, final int port, final BoardDescription description) throws IOException {
        this.lines = new LinkConnection.JsonLines(new TcpTransport(host, port));
        this.description = description;
    }

    @Override
    public BoardDescription getDescription() {
        return description;
    }

    @Override
    public State exchange(final Map<String, Object> inputs) throws IOException, BoardException {
        JSONObject request = new JSONObject().put("cmd", inputs.isEmpty() ? "state" : "update");
        inputs.forEach(request::put);
        JSONObject reply = lines.request(request, TIMEOUT);
        if (!reply.optBoolean("ok")) {
            throw new BoardException("simulation_failed", reply.optString("error", "The simulation has failed"));
        }
        Map<String, Object> values = new LinkedHashMap<>();
        for (Signal signal : description.getSignals()) {
            if (!signal.isInput() && !reply.isNull(signal.getName())) {
                values.put(signal.getName(), signal.fromJson(reply.get(signal.getName())));
            }
        }
        return new State(values, reply.optDouble("sim_time_s", 0), "");
    }

    @Override
    public void close() throws IOException {
        lines.close();
    }
}
