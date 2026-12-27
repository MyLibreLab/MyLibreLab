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

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Pure-Java Modbus-TCP client supporting FC01 (read coils), FC03 (read holding registers), FC04
 * (read input registers), FC05 (write single coil), FC06 (write single register), and FC16 (write
 * multiple registers).
 */
public final class ModbusTcpClient implements AutoCloseable {

    private static final int FC_READ_COILS = 0x01;
    private static final int FC_READ_HOLDING = 0x03;
    private static final int FC_READ_INPUT = 0x04;
    private static final int FC_WRITE_SINGLE_COIL = 0x05;
    private static final int FC_WRITE_SINGLE_REG = 0x06;
    private static final int FC_WRITE_MULTI_REG = 0x10;

    private final Socket socket;
    private final DataInputStream in;
    private final DataOutputStream out;
    private final AtomicInteger transactionId = new AtomicInteger(1);

    public ModbusTcpClient(final String host, final int port, final int timeoutMs) throws IOException {
        this.socket = new Socket();
        this.socket.connect(new InetSocketAddress(host, port), Math.max(50, timeoutMs));
        this.socket.setSoTimeout(Math.max(50, timeoutMs));
        this.socket.setTcpNoDelay(true);
        this.in = new DataInputStream(socket.getInputStream());
        this.out = new DataOutputStream(socket.getOutputStream());
    }

    public boolean[] readCoils(final int unitId, final int startAddress, final int count) throws IOException {
        byte[] pdu = {
                (byte) FC_READ_COILS,
                (byte) (startAddress >>> 8), (byte) startAddress,
                (byte) (count >>> 8), (byte) count
        };
        byte[] resp = exchange(unitId, pdu);
        boolean[] coils = new boolean[count];
        for (int i = 0; i < count; i++) {
            int byteIdx = 2 + (i / 8);
            coils[i] = byteIdx < resp.length && ((resp[byteIdx] >>> (i % 8)) & 1) != 0;
        }
        return coils;
    }

    public int[] readHoldingRegisters(final int unitId, final int startAddress, final int count) throws IOException {
        return readRegisters(unitId, FC_READ_HOLDING, startAddress, count);
    }

    public int[] readInputRegisters(final int unitId, final int startAddress, final int count) throws IOException {
        return readRegisters(unitId, FC_READ_INPUT, startAddress, count);
    }

    public void writeSingleCoil(final int unitId, final int address, final boolean value) throws IOException {
        int raw = value ? 0xFF00 : 0x0000;
        byte[] pdu = {
                (byte) FC_WRITE_SINGLE_COIL,
                (byte) (address >>> 8), (byte) address,
                (byte) (raw >>> 8), (byte) raw
        };
        exchange(unitId, pdu);
    }

    public void writeSingleRegister(final int unitId, final int address, final int value) throws IOException {
        byte[] pdu = {
                (byte) FC_WRITE_SINGLE_REG,
                (byte) (address >>> 8), (byte) address,
                (byte) (value >>> 8), (byte) value
        };
        exchange(unitId, pdu);
    }

    public void writeMultipleRegisters(final int unitId, final int startAddress, final int[] values)
            throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream(6 + values.length * 2);
        baos.write(FC_WRITE_MULTI_REG);
        baos.write((startAddress >>> 8) & 0xFF);
        baos.write(startAddress & 0xFF);
        baos.write((values.length >>> 8) & 0xFF);
        baos.write(values.length & 0xFF);
        baos.write((values.length * 2) & 0xFF);
        for (int v : values) {
            baos.write((v >>> 8) & 0xFF);
            baos.write(v & 0xFF);
        }
        exchange(unitId, baos.toByteArray());
    }

    private int[] readRegisters(final int unitId, final int functionCode, final int startAddress, final int count)
            throws IOException {
        byte[] pdu = {
                (byte) functionCode,
                (byte) (startAddress >>> 8), (byte) startAddress,
                (byte) (count >>> 8), (byte) count
        };
        byte[] resp = exchange(unitId, pdu);
        int byteCount = resp[1] & 0xFF;
        int regCount = Math.min(count, byteCount / 2);
        int[] regs = new int[regCount];
        for (int i = 0; i < regCount; i++) {
            int hi = resp[2 + i * 2] & 0xFF;
            int lo = resp[3 + i * 2] & 0xFF;
            regs[i] = (hi << 8) | lo;
        }
        return regs;
    }

    private synchronized byte[] exchange(final int unitId, final byte[] pdu) throws IOException {
        int tx = transactionId.getAndIncrement() & 0xFFFF;
        out.writeShort(tx);
        out.writeShort(0); // protocol ID = 0 (Modbus)
        out.writeShort(pdu.length + 1); // unitId + PDU
        out.writeByte(unitId & 0xFF);
        out.write(pdu);
        out.flush();

        int respTx = in.readUnsignedShort();
        in.readUnsignedShort(); // protocol ID
        int length = in.readUnsignedShort();
        in.readUnsignedByte(); // unit ID
        byte[] respPdu = new byte[Math.max(0, length - 1)];
        in.readFully(respPdu);

        if (respTx != tx) {
            throw new InstrumentTransport.InstrumentException(
                    InstrumentTransport.InstrumentException.CODE_PROTOCOL,
                    "Modbus transaction ID mismatch: expected " + tx + ", got " + respTx);
        }
        if (respPdu.length >= 2 && (respPdu[0] & 0x80) != 0) {
            int exceptionCode = respPdu[1] & 0xFF;
            throw new InstrumentTransport.InstrumentException(exceptionCode,
                    "Modbus exception 0x" + Integer.toHexString(exceptionCode)
                            + " for function 0x" + Integer.toHexString(pdu[0] & 0xFF));
        }
        return respPdu;
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
