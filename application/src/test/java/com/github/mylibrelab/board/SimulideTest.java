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

import static org.junit.jupiter.api.Assertions.*;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests everything around SimulIDE which works without it.
 */
class SimulideTest {

    private static final Path EXAMPLES = new File("../elements/VirtualMachines/English Examples/Boards").toPath();
    private static final Path UART = EXAMPLES.resolve("UART_Panel/plant.sim1");
    private static final String NEW = "....sendMsgToHost....";

    @TempDir
    Path temporary;

    // ------------------------------------------------------------------ search

    private SimulideLocator locator(final Map<String, String> environment) {
        return new SimulideLocator(environment, List.of(temporary.resolve("base/MyLibreLab").toFile()), List.of());
    }

    private File program(final String folder, final String content) throws IOException {
        Path program = Files.createDirectories(temporary.resolve(folder)).resolve("simulide.exe");
        Files.writeString(program, content);
        assertTrue(program.toFile().setExecutable(true));
        return program.toFile();
    }

    private void parts(final String folder, final String type) throws IOException {
        Files.writeString(Files.createDirectories(temporary.resolve(folder)).resolve("arduinos.xml"),
                "<itemlib><item name=\"" + type + "\" /></itemlib>");
    }

    private static String message(final org.junit.jupiter.api.function.Executable executable) {
        return assertThrows(BoardException.class, executable).getMessage();
    }

    @Test
    void theNewestUsableVersionIsFoundNextToMyLibreLab() throws Exception {
        program("base/SimulIDE_1.1.0", "old");
        File program = program("base/SimulIDE_2/bin", NEW);
        SimulideLocator.Installation found = locator(Map.of()).find("", Set.of());
        assertEquals(program, found.program);
        assertEquals(program.getParentFile(), found.directory);
    }

    @Test
    void theSettingComesBeforeTheVariable() throws Exception {
        File first = program("first", NEW);
        File second = program("second", NEW);
        SimulideLocator locator = locator(Map.of(SimulideLocator.HOME, first.getParent()));
        assertEquals(first, locator.find("", Set.of()).program);
        assertEquals(second, locator.find(second.getPath(), Set.of()).program);
    }

    @Test
    void aMissingSimulideIsExplained() {
        String text = message(() -> locator(Map.of()).find("", Set.of()));
        assertTrue(text.contains("not found") && text.contains("simulide.com") && text.contains("SIMULIDE_HOME"), text);
        text = message(() -> locator(Map.of(SimulideLocator.HOME, "nowhere")).find("", Set.of()));
        assertTrue(text.contains("nowhere") && text.contains("SIMULIDE_HOME"), text);
    }

    @Test
    void anOldSimulideIsExplained() throws Exception {
        File old = program("base/SimulIDE_1.1.0", "Tcp");
        String text = message(() -> locator(Map.of()).find("", Set.of()));
        assertTrue(text.contains("too old") && text.contains(old.getPath()) && text.contains("version 2"), text);
    }

    @ParameterizedTest
    @CsvSource({"SimulIDE_2-R261223.AppImage, true", "simulide-1.1.0.AppImage, false", "SimulIDE.AppImage, true"})
    void anAppImageIsKnownByItsName(final String name, final boolean usable) throws Exception {
        Path program = Files.createDirectories(temporary.resolve("SimulIDE_2")).resolve(name);
        Files.writeString(program, "compressed");
        assertTrue(program.toFile().setExecutable(true));
        if (usable) {
            assertEquals(program.toFile(), locator(Map.of()).find(program.toString(), Set.of()).program);
        } else {
            assertTrue(message(() -> locator(Map.of()).find(program.toString(), Set.of())).contains("too old"));
        }
    }

    @ParameterizedTest
    @CsvSource({"SimulIDE_2-R261223_Lin64, true", "SimulIDE_1.1.0-SR2_Lin64, false"})
    void theProgramForLinuxIsKnownByItsFolder(final String folder, final boolean usable) throws Exception {
        Path program = Files.createDirectories(temporary.resolve(folder)).resolve("simulide.exe");
        Files.write(program, new byte[] {0x7f, 'E', 'L', 'F', 2, 1, 1, 0, 'A', 'I', 2, 0});
        assertTrue(program.toFile().setExecutable(true));
        if (usable) {
            assertEquals(program.toFile(), locator(Map.of()).find(program.toString(), Set.of()).program);
        } else {
            assertTrue(message(() -> locator(Map.of()).find(program.toString(), Set.of())).contains("too old"));
        }
    }

    @Test
    void theBoardsComeFromAnotherVersion() throws Exception {
        program("base/SimulIDE_2", NEW);
        Map<String, String> environment = Map.of("APPDATA", temporary.resolve("roaming").toString());
        String text = message(() -> locator(environment).find("", Set.of("Uno")));
        assertTrue(text.contains("Uno") && text.contains("Arduino and AVR"), text);

        File old = program("base/SimulIDE_1.1.0", "old");
        parts("base/SimulIDE_1.1.0/data", "Uno");
        assertEquals(old.getParentFile(), locator(environment).find("", Set.of("Uno")).directory);

        parts("roaming/simulide/components/Arduino", "Uno");
        assertEquals("SimulIDE_2", locator(environment).find("", Set.of("Uno")).directory.getName(), "installed parts");
    }

    // ------------------------------------------------------------------ circuit

    private File circuit(final String content) throws IOException {
        Path folder = Files.createTempDirectory(temporary, "circuit");
        Files.copy(EXAMPLES.resolve("UART_Panel/firmware/uno_io.hex"), folder.resolve("test.hex"));
        return Files.writeString(folder.resolve("plant.sim1"), content).toFile();
    }

    private static String uno(final String program) {
        return "<circuit version=\"\" >\n\n<item itemtype=\"Subcircuit\" CircId=\"Uno-1\" Pos=\"0,0\" label=\"Uno\" >\n"
                + "<mainCompProps MainCompId=\"mega328-109\" Program=\"" + program + "\" />\n</item>\n";
    }

    private List<String> copy(final File file, final File firmware) throws Exception {
        SimulideCircuit circuit = new SimulideCircuit(file);
        SimulideProfile.load(file, circuit);
        Path folder = Files.createTempDirectory(temporary, "run");
        circuit.write(folder, firmware, new SimulideCircuit.Link(1234, "secret", 38400));
        String script = Files.readString(folder.resolve("data/MyLibreLab/MyLibreLab.as"));
        assertFalse(script.contains("@PORT@") || script.contains("@BAUD@") || script.contains("@DRIVEN@"), script);
        assertTrue(script.contains("PORT = 1234") && script.contains("SECOND/38400"));
        assertTrue(Files.isRegularFile(folder.resolve("firmware.hex")));
        return Files.readAllLines(folder.resolve(SimulideCircuit.COPY));
    }

    private static String attribute(final String line, final String name) {
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile(" " + name + "=\"([^\"]*)\"").matcher(line);
        return matcher.find() ? matcher.group(1) : "";
    }

    /** SimulIDE drops a wire without a message if it can't find one of its ends in the lines before. */
    @ParameterizedTest
    @ValueSource(strings = {"UART_Panel", "Blink_and_Button", "Temperature_Control", "Thermostat_LCD"})
    void everyWireOfTheCopyHasTwoEnds(final String example) throws Exception {
        Map<String, Integer> pins = new HashMap<>();
        Set<String> parts = new java.util.HashSet<>();
        for (String line : copy(EXAMPLES.resolve(example).resolve("plant.sim1").toFile(), null)) {
            if (!attribute(line, "CircId").isEmpty()) {
                assertTrue(parts.add(attribute(line, "CircId")), line);
            }
            for (String name : new String[] {"startpinid", "endpinid"}) {
                String pin = attribute(line, name);
                if (!pin.isEmpty()) {
                    assertTrue(parts.stream().anyMatch(part -> pin.startsWith(part + "-")), line);
                    assertEquals(1, pins.merge(pin, 1, Integer::sum), "one wire at " + pin);
                }
            }
        }
        assertTrue(pins.size() > 10);
    }

    @Test
    void operatedPartsHaveNamesWhichDoNotContainEachOther() throws Exception {
        List<String> lines = copy(UART.toFile(), null);
        String links =
                lines.stream().filter(line -> line.contains("MyLibreLab-9")).map(line -> attribute(line, "Links"))
                        .filter(text -> !text.isEmpty()).findFirst().orElseThrow();
        for (String link : links.split(",")) {
            assertEquals(1, lines.stream().filter(line -> attribute(line, "CircId").contains(link)).count(), link);
        }
        assertEquals(2, links.split(",").length);
    }

    @Test
    void aPushButtonBecomesASwitchInTheCopy() throws Exception {
        File file = circuit(uno("test.hex") + "<item itemtype=\"Push\" CircId=\"Push-7\" Pos=\"0,0\" label=\"SW1\" />\n"
                + "<item itemtype=\"Connector\" uid=\"Connector-1\" startpinid=\"Uno-1-2\" "
                + "endpinid=\"Push-7-switch0pinN\" pointList=\"0,0,8,0\" />\n</circuit>\n");
        String copy = String.join("\n", copy(file, null));
        assertFalse(copy.contains("Push"), copy);
        assertTrue(copy.contains("-switch0pinN"), copy);
    }

    @Test
    void theSignalsAreDerivedFromTheCircuit() throws Exception {
        File file = circuit(Files.readString(UART));
        assertEquals(
                List.of("out D2", "out D9", "out D13", "out A0", "in SW1", "in POT1", "out FILTERED", "out uart.tx",
                        "in uart.rx"),
                SimulideProfile.load(file, new SimulideCircuit(file)).getDescription().getSignals().stream()
                        .map(Signal::toString).collect(Collectors.toList()));
    }

    /** The same file describes the circuit of PyVSM, so both simulators must offer the same signals. */
    @Test
    void theDescriptionIsTheOneOfPyVsm() throws Exception {
        BoardDescription found =
                SimulideProfile.load(UART.toFile(), new SimulideCircuit(UART.toFile())).getDescription();
        BoardDescription expected = BoardDescription.parse(new String(
                SimulideTest.class.getResourceAsStream("uart-panel-description.json").readAllBytes(),
                StandardCharsets.UTF_8));
        assertEquals(expected.getSignals().size(), found.getSignals().size());
        for (int i = 0; i < expected.getSignals().size(); i++) {
            assertTrue(expected.getSignals().get(i).toJson().similar(found.getSignals().get(i).toJson()),
                    expected.getSignals().get(i).toJson() + "\n" + found.getSignals().get(i).toJson());
        }
        assertTrue(expected.getUart().similar(found.getUart()));
    }

    @Test
    void mistakesInTheCircuitAreNamed() throws Exception {
        File empty = circuit("<circuit >\n</circuit>\n");
        assertTrue(message(() -> new SimulideCircuit(empty)).contains("contains no board"));
        File other = circuit("{}");
        assertTrue(message(() -> new SimulideCircuit(other)).contains("isn't a circuit"));
        File none = circuit(uno("") + "</circuit>\n");
        assertTrue(message(() -> copy(none, null)).contains("no firmware"));
        File missing = circuit(uno("missing.hex") + "</circuit>\n");
        assertTrue(message(() -> copy(missing, null)).contains("missing.hex doesn't exist"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"{'param': 'SW9.closed'} | no part with the label SW9",
            "{'param': 'SW1.color'} | no property color", "{'pin': 'D77'} | no pin D77", "{'bus': 1} | unknown sink"})
    void mistakesInTheDescriptionAreNamed(final String sink, final String reason) throws Exception {
        File file = circuit(Files.readString(UART));
        Files.writeString(file.toPath().resolveSibling("plant.link.json"),
                ("{'format': 'board-link-profile/1', 'signals': [{'name': 'x', 'direction': 'in', 'type': 'bool', "
                        + "'sink': " + sink + "}]}").replace('\'', '"'));
        String text = message(() -> SimulideProfile.load(file, new SimulideCircuit(file)));
        assertTrue(text.contains(reason) && text.contains("plant.link.json"), text);
    }

    @Test
    void theDescriptionMustFitTheBoard() throws Exception {
        File file = circuit(Files.readString(UART));
        Files.writeString(file.toPath().resolveSibling("plant.link.json"),
                "{\"format\": \"board-link-profile/1\", \"board\": \"pic18f452\", \"signals\": []}");
        String text = message(() -> SimulideProfile.load(file, new SimulideCircuit(file)));
        assertTrue(text.contains("pic18f452") && text.contains("Arduino Uno"), text);
    }

    @Test
    void aDamagedFirmwareIsNotStarted() throws Exception {
        Path file = temporary.resolve("firmware.hex");
        String good = Files.readString(EXAMPLES.resolve("UART_Panel/firmware/uno_io.hex"));
        Files.writeString(file, good);
        SimulideCircuit.checkFirmware(file.toFile());
        char digit = good.charAt(12);
        Files.writeString(file, good.substring(0, 12) + (digit == '0' ? '1' : '0') + good.substring(13));
        assertTrue(message(() -> SimulideCircuit.checkFirmware(file.toFile())).contains("isn't a valid HEX file"));
        Files.writeString(file, good.substring(0, good.indexOf(":00000001")));
        assertTrue(message(() -> SimulideCircuit.checkFirmware(file.toFile())).contains("not a complete HEX file"));
        Files.write(file, new byte[] {0x7F, 'E', 'L', 'F', 0, 1, 2});
        assertTrue(message(() -> SimulideCircuit.checkFirmware(file.toFile())).contains("isn't a valid HEX file"));
    }

    // ------------------------------------------------------------------ connection

    private static Socket connect(final SimulideLink link, final String hello) throws IOException {
        Socket socket = new Socket(InetAddress.getLoopbackAddress(), link.getPort());
        send(socket, hello);
        return socket;
    }

    private static void send(final Socket socket, final String line) throws IOException {
        socket.getOutputStream().write((line + "\n").getBytes(StandardCharsets.US_ASCII));
    }

    @Test
    void settingsAreSentAgainWhenTheCircuitRestarts() throws Exception {
        try (SimulideLink link = new SimulideLink()) {
            link.prepare(Map.of("V 0", "V 0 1"));
            for (int i = 0; i < 2; i++) {
                try (Socket socket = connect(link, "H 1 " + link.getToken())) {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                    assertEquals("V 0 1", reader.readLine());
                    assertTrue(reader.readLine().startsWith("Q "));
                    send(socket, "R");
                    assertEquals("V 0 1", reader.readLine(), "switched off and on");
                }
            }
        }
    }

    @Test
    void anotherProgramCannotConnect() throws Exception {
        try (SimulideLink link = new SimulideLink(); Socket socket = connect(link, "H 1 wrong")) {
            assertEquals(-1, socket.getInputStream().read());
            assertFalse(link.awaitStart(100));
        }
    }

    @Test
    void aWriteReturnsWhenTheCircuitHasGotIt() throws Exception {
        try (SimulideLink link = new SimulideLink(); Socket socket = connect(link, "H 1 " + link.getToken())) {
            send(socket, "S 1000000000000 0 2.5;0.25; ");
            assertTrue(link.awaitStart(5000));
            assertEquals(1, link.getState().seconds);
            assertArrayEquals(new double[] {2.5, 0.25}, link.getState().values);
            Transport port = link.openPort();
            Thread writer = new Thread(() -> assertDoesNotThrow(() -> port.write(new byte[] {0x0A, (byte) 0xFF})));
            send(socket, "S 1050000000000 0 2.5;0.25; ");
            writer.start();
            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            assertEquals("Q 0", reader.readLine());
            assertEquals("T 0aff", reader.readLine());
            assertEquals("Q 1", reader.readLine());
            writer.join(200);
            assertTrue(writer.isAlive(), "waits");
            send(socket, "S 1100000000000 1 2.5;0.25; 48C3");
            writer.join(5000);
            assertFalse(writer.isAlive());
            assertArrayEquals(new byte[] {0x48, (byte) 0xC3}, port.read(1000));
            assertTrue(ElementRunner.until(5, () -> ElementRunner.unchecked(() -> link.getState().paused)),
                    "paused");
        }
    }
}
