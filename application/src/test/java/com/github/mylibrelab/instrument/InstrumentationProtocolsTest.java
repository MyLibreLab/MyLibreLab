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

package com.github.mylibrelab.instrument;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

class InstrumentationProtocolsTest {

    @Test
    void scpiClientQueriesLoopbackInstrumentAndHandlesTimeout() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            int port = server.getLocalPort();
            ExecutorService exec = Executors.newSingleThreadExecutor();
            exec.submit(() -> runMockScpiServer(server));
            try (ScpiClient scpi = ScpiClient.open("tcpip://127.0.0.1:" + port, 500)) {
                assertTrue(scpi.isOpen());
                assertEquals("MyLibreLab,MockDMM,SN001,1.0", scpi.identify());
                assertEquals(3.305, scpi.queryDouble(":MEAS:VOLT?"), 1e-6);
                assertArrayEquals(new double[] {1.0, 2.5, -0.5}, scpi.queryDoubleArray(":TRACE:DATA?"), 1e-6);
                assertTrue(scpi.waitForOperationComplete());
                assertThrows(InstrumentTransport.InstrumentException.class, () -> scpi.query(":SILENT?"));
            } finally {
                exec.shutdownNow();
            }
        }
    }

    @Test
    void restClientSupportsGetPostPutDeleteWithHeaders() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/api/echo", exchange -> {
            String method = exchange.getRequestMethod();
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String token = exchange.getRequestHeaders().getFirst("X-Token");
            String reply = method + ":" + token + ":" + body;
            byte[] bytes = reply.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("X-Server", "MyLibreLabTest");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/api/echo";
            RestClient client = new RestClient();
            Map<String, String> headers = Map.of("X-Token", "abc123");

            RestClient.Response get = client.get(url, headers, 2000);
            assertTrue(get.isSuccess());
            assertEquals("GET:abc123:", get.body());

            RestClient.Response post = client.post(url, "{\"v\":42}", "application/json", headers, 2000);
            assertEquals(200, post.statusCode());
            assertEquals("POST:abc123:{\"v\":42}", post.body());

            RestClient.Response put = client.put(url, "update", "text/plain", headers, 2000);
            assertEquals("PUT:abc123:update", put.body());

            RestClient.Response del = client.delete(url, headers, 2000);
            assertEquals("DELETE:abc123:", del.body());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void modbusTcpClientReadsWritesRegistersAndSurfacesExceptions() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            int port = server.getLocalPort();
            ExecutorService exec = Executors.newSingleThreadExecutor();
            exec.submit(() -> runMockModbusServer(server));
            try (ModbusTcpClient mb = new ModbusTcpClient("127.0.0.1", port, 1000)) {
                mb.writeSingleRegister(1, 10, 1234);
                mb.writeMultipleRegisters(1, 11, new int[] {5678, 9012});
                int[] regs = mb.readHoldingRegisters(1, 10, 3);
                assertArrayEquals(new int[] {1234, 5678, 9012}, regs);
                assertThrows(InstrumentTransport.InstrumentException.class,
                        () -> mb.readHoldingRegisters(1, 999, 1));
            } finally {
                exec.shutdownNow();
            }
        }
    }

    @Test
    void mqttLightClientConnectsPublishesSubscribesAndReceivesMessages() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            int port = server.getLocalPort();
            ExecutorService exec = Executors.newSingleThreadExecutor();
            exec.submit(() -> runMockMqttBroker(server));
            try (MqttLightClient mqtt = new MqttLightClient("127.0.0.1", port, "test-client", 1000)) {
                mqtt.subscribe("lab/temp");
                mqtt.publish("lab/temp", "23.4");
                MqttLightClient.Message msg = mqtt.pollMessage(1000);
                assertNotNull(msg);
                assertEquals("lab/temp", msg.topic());
                assertEquals("23.4", msg.payload());
            } finally {
                exec.shutdownNow();
            }
        }
    }

    @Test
    void udpChannelSendsAndReceivesDatagrams() throws Exception {
        try (UdpChannel receiver = new UdpChannel(0);
                UdpChannel sender = new UdpChannel()) {
            sender.sendText("127.0.0.1", receiver.getLocalPort(), "PING-DAQ");
            assertEquals("PING-DAQ", receiver.receiveText(128, 1000));
        }
    }

    private static void runMockScpiServer(final ServerSocket server) {
        try (Socket s = server.accept();
                BufferedReader r =
                        new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                PrintWriter w =
                        new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true)) {
            String line;
            while ((line = r.readLine()) != null) {
                switch (line.trim()) {
                    case "*IDN?":
                        w.println("MyLibreLab,MockDMM,SN001,1.0");
                        break;
                    case ":MEAS:VOLT?":
                        w.println("3.305");
                        break;
                    case ":TRACE:DATA?":
                        w.println("1.0,2.5,-0.5");
                        break;
                    case "*OPC?":
                        w.println("1");
                        break;
                    default:
                        // Intentionally silent to test timeout handling
                        break;
                }
            }
        } catch (IOException ignored) {
            // Socket closed by test cleanup.
        }
    }

    private static void runMockModbusServer(final ServerSocket server) {
        int[] registers = new int[64];
        try (Socket s = server.accept();
                DataInputStream in = new DataInputStream(s.getInputStream());
                DataOutputStream out = new DataOutputStream(s.getOutputStream())) {
            while (!s.isClosed()) {
                int tx = in.readUnsignedShort();
                in.readUnsignedShort();
                int len = in.readUnsignedShort();
                int unit = in.readUnsignedByte();
                byte[] pdu = new byte[len - 1];
                in.readFully(pdu);
                int fc = pdu[0] & 0xFF;
                int addr = ((pdu[1] & 0xFF) << 8) | (pdu[2] & 0xFF);
                if (fc == 0x06) {
                    registers[addr] = ((pdu[3] & 0xFF) << 8) | (pdu[4] & 0xFF);
                    writeMbap(out, tx, unit, pdu);
                } else if (fc == 0x10) {
                    int count = ((pdu[3] & 0xFF) << 8) | (pdu[4] & 0xFF);
                    for (int i = 0; i < count; i++) {
                        registers[addr + i] = ((pdu[6 + i * 2] & 0xFF) << 8) | (pdu[7 + i * 2] & 0xFF);
                    }
                    writeMbap(out, tx, unit, new byte[] {0x10, pdu[1], pdu[2], pdu[3], pdu[4]});
                } else if (fc == 0x03) {
                    int count = ((pdu[3] & 0xFF) << 8) | (pdu[4] & 0xFF);
                    if (addr + count > registers.length) {
                        writeMbap(out, tx, unit, new byte[] {(byte) 0x83, 0x02});
                    } else {
                        byte[] resp = new byte[2 + count * 2];
                        resp[0] = 0x03;
                        resp[1] = (byte) (count * 2);
                        for (int i = 0; i < count; i++) {
                            resp[2 + i * 2] = (byte) (registers[addr + i] >>> 8);
                            resp[3 + i * 2] = (byte) registers[addr + i];
                        }
                        writeMbap(out, tx, unit, resp);
                    }
                }
            }
        } catch (IOException ignored) {
            // Socket closed by test cleanup.
        }
    }

    private static void writeMbap(final DataOutputStream out, final int tx, final int unit, final byte[] pdu)
            throws IOException {
        out.writeShort(tx);
        out.writeShort(0);
        out.writeShort(pdu.length + 1);
        out.writeByte(unit);
        out.write(pdu);
        out.flush();
    }

    private static void runMockMqttBroker(final ServerSocket server) {
        try (Socket s = server.accept();
                DataInputStream in = new DataInputStream(s.getInputStream());
                DataOutputStream out = new DataOutputStream(s.getOutputStream())) {
            while (!s.isClosed()) {
                int header = in.readUnsignedByte();
                int remLen = in.readUnsignedByte();
                byte[] body = new byte[remLen];
                in.readFully(body);
                int type = header & 0xF0;
                if (type == 0x10) {
                    out.write(new byte[] {0x20, 0x02, 0x00, 0x00});
                    out.flush();
                } else if (type == 0x80) {
                    out.write(new byte[] {(byte) 0x90, 0x03, body[0], body[1], 0x00});
                    out.flush();
                } else if (type == 0x30) {
                    // Echo PUBLISH back to subscriber
                    out.writeByte(header);
                    out.writeByte(remLen);
                    out.write(body);
                    out.flush();
                } else if (type == 0xE0) {
                    break;
                }
            }
        } catch (IOException ignored) {
            // Socket closed by test cleanup.
        }
    }
}
