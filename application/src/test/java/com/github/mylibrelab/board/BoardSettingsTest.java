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

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BoardSettingsTest {

    @TempDir
    Path folder;

    private static String names(final BoardDescription description) {
        return description.getSignals().stream().map(Signal::toString).collect(Collectors.joining(", "));
    }

    @Test
    void addressesOfRealBoards() throws BoardException {
        BoardAddress board = BoardAddress.parse(" firmata://COM5?baud=115200 ");
        assertTrue(board.isSerial());
        assertEquals("COM5", board.getTarget());
        assertEquals(115200, board.getBaud());
        assertEquals("/dev/ttyACM0", BoardAddress.parse("uart:///dev/ttyACM0").getTarget());
        assertFalse(BoardAddress.parse("firmata://127.0.0.1:3030").isSerial());
        assertTrue(BoardAddress.parse("simulator:firmata").isSimulator());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "COM3", "link://COM3", "link://host:0", "link://host:99999", "firmata://", "simulator:",
            "http://x:1"})
    void wrongAddressesAreExplained(final String address) {
        assertTrue(assertThrows(BoardException.class, () -> BoardAddress.parse(address)).getMessage()
                .contains("simulator"));
    }

    @Test
    void pinsAreSignals() throws BoardException {
        BoardDescription pins =
                BoardDescription.ofPins("led: D13 output; button: d2 pullup\n heat: D9 pwm;; knob: A0 analog");
        assertEquals("in led, out button, in heat, out knob", names(pins));
        assertEquals("D2", pins.find("button", false).getPin());
        assertEquals(1.0, pins.find("heat", true).convert(7.0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"led D13 output", "led: D13", "led: D13 servo", "a: D1 input; b: D1 output",
            "a: D1 input; a: D2 input"})
    void wrongPinsAreExplained(final String pins) {
        assertThrows(BoardException.class, () -> BoardDescription.ofPins(pins));
    }

    @Test
    void connectedSignalsKeepTheirPlaces() throws BoardException {
        BoardDescription old = BoardDescription.ofPins("a: D1 input; b: D2 input; c: D3 input; x: D4 output");
        BoardDescription latest = BoardDescription.ofPins("n: D9 input; c: D3 input; x: D4 output");
        assertEquals("out c, out n, in x",
                names(old.update(latest, List.of())).replace("out n, out c", "out c, out n"));
        assertEquals("out a, out b, out c, out n, in x", names(old.update(latest, List.of(old.getSignals().get(2)))));
        BoardDescription changed = BoardDescription.ofPins("a: A1 analog");
        assertThrows(BoardException.class, () -> old.update(changed, List.of(old.getSignals().get(0))));
    }

    @Test
    void aDescriptionSurvivesSaving() throws BoardException {
        BoardDescription pins = BoardDescription.ofPins("led: D13 output");
        assertEquals("D13", BoardDescription.parse(pins.toText()).getSignals().get(0).getPin());
        assertTrue(BoardDescription.parse("").getSignals().isEmpty());
        assertThrows(BoardException.class, () -> BoardDescription.parse("{}"));
        assertThrows(BoardException.class, () -> BoardDescription.parse("{broken"));
    }

    @Test
    void filesInTheProjectAreSavedRelative() {
        File project = folder.toFile();
        assertEquals("sim/plant.json", BoardSettings.relativize(project, new File(project, "sim/plant.json")));
        assertTrue(
                new File(BoardSettings.relativize(project, new File(project.getParentFile(), "x.json"))).isAbsolute());
    }

    @Test
    void thePinsOfAPicNeedAProgram() throws BoardException {
        BoardSettings settings = new BoardSettings();
        settings.connection = "simulator:firmata";
        settings.plant = "plant.json";
        settings.folder = folder.toFile();
        settings.pins = "led: RB1 output";
        assertTrue(assertThrows(BoardException.class, settings::createConnector).getMessage()
                .contains("RB1 belongs to a PIC"));
        settings.pins = "led: D13 output";
        assertNotNull(settings.createConnector());
    }

    @Test
    void theSimulatorNeedsAPlant() throws BoardException {
        BoardSettings settings = new BoardSettings();
        assertThrows(BoardException.class, settings::createConnector);
        settings.plant = "missing.json";
        settings.folder = folder.toFile();
        BoardConnector connector = settings.createConnector();
        assertTrue(assertThrows(BoardException.class, () -> connector.open(text -> {
        })).getMessage().contains("missing.json"));
    }

    private Path create(final String name) throws IOException {
        Path file = folder.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "x");
        assertTrue(file.toFile().setExecutable(true));
        return file;
    }

    private static PyVsmLocator locator(final Map<String, String> environment, final Path base) {
        return new PyVsmLocator(environment, List.of(base.toFile()));
    }

    @Test
    void pyVsmIsFoundNextToMyLibreLab() throws Exception {
        create("pyvsm/pyvsm/link/__init__.py");
        Path python = create("bin/python.exe");
        PyVsmLocator.Command command =
                locator(Map.of("Path", python.getParent().toString()), folder.resolve("MyLibreLab/application"))
                        .find("");
        assertEquals(List.of(python.toString(), "-m", "pyvsm"), command.arguments);
        assertEquals(folder.resolve("pyvsm").toFile(), command.directory);
    }

    @Test
    void theSettingComesBeforeTheEnvironmentAndThePath() throws Exception {
        String chosen = create("chosen/pyvsm-0.2.0-windows-x64.exe").toString();
        String home = create("home/other.exe").toString();
        Path path = create("path/pyvsm.exe");
        Path nowhere = folder.resolve("x");
        Map<String, String> environment = Map.of("PATH", path.getParent().toString(), "PYVSM_HOME", home);
        assertEquals(List.of(chosen), locator(environment, nowhere).find(chosen).arguments);
        assertEquals(List.of(home), locator(environment, nowhere).find("").arguments);
        assertEquals(List.of(path.toString()),
                locator(Map.of("PATH", path.getParent().toString()), nowhere).find("").arguments);
    }

    @Test
    void aMissingPyVsmIsExplained() throws Exception {
        String message =
                assertThrows(BoardException.class, () -> locator(Map.of(), folder.resolve("x")).find("")).getMessage();
        assertTrue(message.contains("PYVSM_HOME") && message.contains("github.com/Foadsf/pyvsm"), message);
        create("old/pyvsm/__main__.py");
        assertTrue(assertThrows(BoardException.class,
                () -> locator(Map.of(), folder).find(folder.resolve("old").toString())).getMessage()
                        .contains("too old"));
        create("new/pyvsm/link/__init__.py");
        assertTrue(assertThrows(BoardException.class,
                () -> locator(Map.of(), folder).find(folder.resolve("new").toString())).getMessage()
                        .contains("Python"));
    }

    @Test
    void writingToABoardNeedsAPort() throws Exception {
        Path program = create("bin/avrdude.exe");
        AvrToolchain tools = new AvrToolchain(Map.of("PATH", program.getParent().toString()));
        assertThrows(BoardException.class, () -> tools.flashCommand(new File("a.hex"), " "));
        assertThrows(BoardException.class, () -> tools.flashCommand(new File("a.hex"), null));
        List<String> command = tools.flashCommand(new File("a.hex"), "PORT_OF_THE_USER");
        assertEquals("PORT_OF_THE_USER", command.get(command.indexOf("-P") + 1));
        assertTrue(assertThrows(BoardException.class, () -> new AvrToolchain(Map.of()).compile("", folder.toFile()))
                .getMessage()
                .contains("avr-gcc"));
    }
}
