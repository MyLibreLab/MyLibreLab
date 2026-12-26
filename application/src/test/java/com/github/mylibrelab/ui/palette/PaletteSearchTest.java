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

package com.github.mylibrelab.ui.palette;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import VisualLogic.Tools;

class PaletteSearchTest {

    private static final String ELEMENTS = Path.of("..", "elements").toAbsolutePath().normalize().toString();

    private static PaletteEntry circuit;
    private static PaletteEntry front;

    @BeforeAll
    static void loadCatalog() {
        circuit = PaletteCatalog.load(ELEMENTS, PaletteCatalog.CIRCUIT);
        front = PaletteCatalog.load(ELEMENTS, PaletteCatalog.FRONT);
    }

    private static List<String> ids(final PaletteEntry root, final String query) {
        return new PaletteSearch(root).find(query).stream().map(PaletteEntry::getId).collect(Collectors.toList());
    }

    private static void assertAmongFirst(final PaletteEntry root, final String query, final String id) {
        List<String> found = ids(root, query);
        List<String> first = found.subList(0, Math.min(5, found.size()));
        assertTrue(first.contains(id), query + " finds " + first + " instead of " + id);
    }

    @Test
    void catalogContainsCategoriesAndElements() {
        assertTrue(circuit.elements().count() > 300);
        assertTrue(front.elements().count() > 200);
        PaletteEntry and = PaletteCatalog.find(circuit, "/CircuitElements/Boolean/AND");
        assertNotNull(and);
        assertFalse(and.isCategory());
        assertEquals("AND-Gate", and.getName());
        assertEquals(List.of("Boolean"), and.getCategoryNames());
        assertEquals("NORMAL", and.getParameters()[5]);
        assertEquals("/CircuitElements/Boolean/AND", and.getParameters()[0]);
    }

    @Test
    void trailingSlashAndUnknownPaths() {
        assertNotNull(PaletteCatalog.find(circuit, "/CircuitElements/MCU/StackInterpreter/"));
        assertNull(PaletteCatalog.find(circuit, "/CircuitElements/DoesNotExist"));
        assertTrue(PaletteCatalog.load(ELEMENTS, "/DoesNotExist").getChildren().isEmpty());
    }

    @Test
    void findsNames() {
        assertAmongFirst(circuit, "and", "AND");
        assertAmongFirst(circuit, "random", "Random");
        assertAmongFirst(circuit, "flip flop", "DFlipFlop");
        assertAmongFirst(front, "oscillo", "Oscilloscope_3_0");
        assertAmongFirst(front, "LED", "LED");
    }

    @Test
    void ignoresCaseAccentsAndOrder() {
        assertEquals(ids(front, "led red"), ids(front, "RED Led"));
        assertFalse(ids(front, "movil").isEmpty());
    }

    @Test
    void allWordsHaveToMatch() {
        assertTrue(ids(circuit, "and zzz").isEmpty());
        assertTrue(ids(circuit, "  ").isEmpty());
        assertTrue(ids(circuit, "?!").isEmpty());
    }

    @Test
    void findsLabViewTerms() {
        assertAmongFirst(circuit, "While Loop", "While");
        assertAmongFirst(circuit, "Case Structure", "Decision");
        assertAmongFirst(circuit, "formula node", "Math Calc");
        assertAmongFirst(circuit, "wait (ms)", "Delay");
        assertAmongFirst(circuit, "shift register", "Speicher");
        assertAmongFirst(circuit, "Concatenate Strings", "Concat");
        assertAmongFirst(front, "waveform chart", "TimeGraph");
        assertAmongFirst(front, "waveform graph", "Oscilloscope_3_0");
        assertAmongFirst(front, "knob", "Regler");
    }

    @Test
    void synonymsAreFoundWhileTyping() {
        assertAmongFirst(circuit, "case str", "Decision");
    }

    @Test
    void synonymsReplaceSingleWords() {
        assertAmongFirst(circuit, "constant double", "Const");
        assertAmongFirst(circuit, "integer constant", "IntConst");
        assertAmongFirst(circuit, "double to string", "DBL2STR");
    }

    @Test
    void commonElementsComeFirst() {
        assertEquals("addierer", ids(circuit, "add").get(0));
        assertEquals("DBL2STR", ids(circuit, "double to string").get(0));
        assertEquals("While", ids(circuit, "while loop").get(0));
        assertTrue(ids(circuit, "double to string").size() < 20);
    }

    @Test
    void exactNamesComeFirst() {
        for (PaletteEntry root : List.of(circuit, front)) {
            PaletteSearch search = new PaletteSearch(root);
            List<String> wrong = root.elements().map(PaletteEntry::getName).distinct()
                    .filter(name -> !search.find(name).get(0).getName().equals(name)).collect(Collectors.toList());
            assertEquals(List.of(), wrong);
        }
    }

    @Test
    void exactNamesInOtherCaseFindTheUsualElement() {
        // There are elements for microcontrollers with the names ADD, AND, NOT and "Input Pin".
        assertEquals("addierer", ids(circuit, "add").get(0));
        assertEquals("Input Pin", new PaletteSearch(circuit).find("Input Pin").get(0).getName());
        assertEquals("InputPin", ids(circuit, "input pin").get(0));
        assertEquals("NOT", ids(circuit, "not").get(0));
        assertEquals("NOT-Gate", new PaletteSearch(circuit).find("not").get(0).getName());
        assertEquals("HexToBytes", ids(circuit, "hex to bytes").get(0));
        assertEquals("LED_rectangle", ids(front, "rectangle led").get(0));
    }

    @Test
    void everySynonymFindsSomething() {
        PaletteSearch circuitSearch = new PaletteSearch(circuit);
        PaletteSearch frontSearch = new PaletteSearch(front);
        List<String> useless = new ArrayList<>();
        for (Map.Entry<String, List<String>> synonym : PaletteSearch.getSynonyms().entrySet()) {
            for (String alternative : synonym.getValue()) {
                if (circuitSearch.find(alternative).isEmpty() && frontSearch.find(alternative).isEmpty()) {
                    useless.add(synonym.getKey() + " = " + alternative);
                }
            }
        }
        assertEquals(List.of(), useless);
    }

    @Test
    void namesAreEnglish() {
        List<String> foreign = List.of("addierer", "ampel", "anzeige", "barrera", "bombillo", "cilindro", "cinta",
                "derivation", "fotocelula", "fuctions", "gatter", "gruppierer", "halbaddierer", "helligkeit", "intput",
                "interruptor", "multiplizierer", "physik", "puerta", "registrador", "relais", "schalter", "semaforo",
                "senkrechter", "sinus", "subtrahierer", "summ", "termometro", "ultrasonidos", "volladdierer",
                "wurf", "zähler");
        List<String> found = Stream.of(circuit, front).flatMap(PaletteSearchTest::all).map(PaletteEntry::getName)
                .filter(name -> List.of(name.toLowerCase(Locale.ROOT).split("[^\\p{L}]+")).stream()
                        .anyMatch(foreign::contains))
                .collect(Collectors.toList());
        assertEquals(List.of(), found);
    }

    private static Stream<PaletteEntry> all(final PaletteEntry entry) {
        return Stream.concat(Stream.of(entry), entry.getChildren().stream().flatMap(PaletteSearchTest::all));
    }

    @Test
    void namesOfTheFoldersStillFindElements() {
        assertAmongFirst(circuit, "gruppierer", "Gruppierer");
        assertAmongFirst(circuit, "group", "Gruppierer");
        assertAmongFirst(front, "termometro", "Termometro");
    }

    @Test
    void namesAreReadable() {
        assertEquals("Tank", PaletteEntry.readableName("Tank_JV"));
        assertEquals("Air Compass", PaletteEntry.readableName("Air_Compass_JV"));
        assertEquals("JV", PaletteEntry.readableName("JV"));
    }

    @Test
    void hiddenInitialsDoNotMakeNamesEqual() {
        List<String> merged = new ArrayList<>();
        Stream.of(circuit, front).flatMap(PaletteSearchTest::all).filter(PaletteEntry::isCategory)
                .forEach(category -> category.getChildren().stream().filter(entry -> !entry.isCategory())
                        .collect(Collectors.groupingBy(PaletteEntry::getName)).values().stream()
                        .filter(same -> same.stream().map(PaletteSearchTest::captionInFile).distinct().count() > 1)
                        .forEach(same -> merged.add(same.get(0).getPath())));
        assertEquals(List.of(), merged);
    }

    private static String captionInFile(final PaletteEntry entry) {
        return Tools.getProertiesFromDefinitionFile(entry.getDirectory()).captionInternationalized;
    }

    @Test
    void differentElementsHaveDifferentNames() {
        for (String name : List.of("Control", "Numeric Control", "Gauge")) {
            assertEquals(1, count(front, "/FrontElements/2Numerisch", name), name);
        }
        assertEquals(1, count(front, "/FrontElements/2Boolean", "Button"));
        assertEquals(1, count(circuit, "/CircuitElements/Analoge Elemente", "FrequencyGenerator (sine)"));
        assertEquals(1, count(circuit, "/CircuitElements/Analoge Elemente", "FrequencyGenerator (waveforms)"));
        assertEquals(0, count(circuit, "/CircuitElements/Analoge Elemente", "FrequencyGenerator"));
    }

    private static long count(final PaletteEntry root, final String category, final String name) {
        return PaletteCatalog.find(root, category).getChildren().stream().filter(e -> e.getName().equals(name)).count();
    }

    @Test
    void longNamesAreBrokenIntoLines() {
        FontMetrics metrics = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics()
                .getFontMetrics(new Font(Font.DIALOG, Font.PLAIN, 12));
        assertEquals(List.of("AND"), PaletteEntryRenderer.wrap("AND", metrics, 80, 2));
        for (String name : List.of("Counter and Time Functions and even more",
                "Donaudampfschifffahrtsgesellschaft x")) {
            List<String> lines = PaletteEntryRenderer.wrap(name, metrics, 80, 2);
            assertTrue(lines.size() <= 2);
            lines.forEach(line -> assertTrue(metrics.stringWidth(line) <= 80, line));
        }
    }
}
