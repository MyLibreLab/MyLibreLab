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

package com.github.mylibrelab.storage;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Standard JDBC/SQLite time-series measurement logger using {@code java.sql} (included in the
 * jlink runtime) for structured test-bench archival and querying.
 */
public final class SqlDataLogger implements AutoCloseable {

    private final Connection connection;

    public record MeasurementRow(long id, double timestampSec, String channel, double value, String unit) {}

    public SqlDataLogger(final String jdbcUrl) throws SQLException {
        this(DriverManager.getConnection(jdbcUrl));
    }

    public SqlDataLogger(final Connection connection) throws SQLException {
        this.connection = connection;
        ensureSchema();
    }

    private void ensureSchema() throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS measurements ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "timestamp_sec REAL NOT NULL, "
                    + "channel TEXT NOT NULL, "
                    + "val REAL NOT NULL, "
                    + "unit TEXT)");
        }
    }

    public void insert(final double timestampSec, final String channel, final double value, final String unit)
            throws SQLException {
        String sql = "INSERT INTO measurements (timestamp_sec, channel, val, unit) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setDouble(1, timestampSec);
            ps.setString(2, channel);
            ps.setDouble(3, value);
            ps.setString(4, unit == null ? "" : unit);
            ps.executeUpdate();
        }
    }

    public List<MeasurementRow> queryChannel(final String channel) throws SQLException {
        String sql = "SELECT id, timestamp_sec, channel, val, unit FROM measurements "
                + "WHERE channel = ? ORDER BY timestamp_sec ASC";
        List<MeasurementRow> rows = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, channel);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new MeasurementRow(
                            rs.getLong(1), rs.getDouble(2), rs.getString(3), rs.getDouble(4), rs.getString(5)));
                }
            }
        }
        return rows;
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }
}
