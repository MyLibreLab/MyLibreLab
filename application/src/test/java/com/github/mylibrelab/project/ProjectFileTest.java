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

package com.github.mylibrelab.project;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.charset.Charset;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ProjectFileTest {

    private static final String EOL = System.lineSeparator();

    private static ProjectFile file(final String content) {
        return new ProjectFile(content.getBytes(UTF_8));
    }

    private static String mainVm(final ProjectFile file) {
        return file.get(ProjectFile.MAIN_VM);
    }

    private static String content(final ProjectFile file) {
        return new String(file.toBytes(), UTF_8);
    }

    @ParameterizedTest
    @ValueSource(strings = {"MAINVM= Main.vlogic", "MAINVM=Main.vlogic\n", "MAINVM          = Main.vlogic\r\n",
            " mainvm\t=\tMain.vlogic \rOTHER=1", "MAINVM= Other.vlogic\nMAINVM= Main.vlogic\n",
            "comment\n\n=\nMAINVM = Main.vlogic", "\r\nMAINVM= Main.vlogic\nPROJECTTYPE=\n"})
    void readsAllSpellingsOfTheMainVm(final String content) {
        assertEquals("Main.vlogic", mainVm(file(content)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "\r\n", "MAINVM", "MAINVM=", "MAINVM= \r\n", "MAINVM\n= Main.vlogic", "XMAINVM= a"})
    void missingValueIsEmpty(final String content) {
        assertEquals("", mainVm(file(content)));
    }

    @Test
    void valueMayContainSeparator() {
        assertEquals("a = b.vlogic", mainVm(file("MAINVM= a = b.vlogic\n")));
    }

    @Test
    void onlyTheValueIsReplaced() {
        ProjectFile file = file("# a\r\nMAINVM          = Main.vlogic \r\nFUTURE= x\r\nPROJECTTYPE     = \r\n\r\n");
        assertEquals("# a\r\nMAINVM          = New.vlogic \r\nFUTURE= x\r\nPROJECTTYPE     = SPS\r\n\r\n",
                content(file.with("MAINVM", "New.vlogic").with("PROJECTTYPE", "SPS")));
    }

    @Test
    void lastValueIsReplaced() {
        assertEquals("MAINVM= a\nMAINVM= c\n", content(file("MAINVM= a\nMAINVM= b\n").with("MAINVM", "c")));
    }

    @Test
    void newValueUsesTheLineEndOfTheFile() {
        assertEquals("MAINVM= a" + EOL, content(file("").with("MAINVM", "a")));
        assertEquals("\nMAINVM= a\n", content(file("\n").with("MAINVM", "a")));
        assertEquals("X= 1\r\nY= 2\r\nMAINVM= a\r\n", content(file("X= 1\r\nY= 2").with("MAINVM", "a")));
    }

    @Test
    void unchangedValueKeepsTheFile() {
        ProjectFile file = file("\r\n");
        assertSame(file, file.with("MAINVM", ""));
    }

    @Test
    void lineBreaksAreRejected() {
        ProjectFile file = file("");
        assertThrows(IllegalArgumentException.class, () -> file.with("MAINVM", "a\nPROJECTTYPE= SPS"));
    }

    @ParameterizedTest
    @CsvSource({"UTF-8", "windows-1252"})
    void readsNonAsciiNames(final String charset) {
        byte[] bytes = "MAINVM= \u00dcbung \u00f1.vlogic\r\n".getBytes(Charset.forName(charset));
        // The fallback is the charset of the operating system, which only is comparable for Western ones.
        assumeTrue("UTF-8".equals(charset) || "\u00dc".equals(LegacyText.decode(new byte[] {(byte) 0xdc})));

        assertEquals("\u00dcbung \u00f1.vlogic", mainVm(new ProjectFile(bytes)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\u00dcbung.vlogic", "\u041f\u0440\u0438\u043c\u0435\u0440.vlogic", "\u00c3\u00bc.vlogic"})
    void writesNonAsciiNames(final String name) {
        ProjectFile file = file("").with("MAINVM", name);
        assertEquals(name, mainVm(new ProjectFile(file.toBytes())));
    }

    @Test
    void anyContentIsPreserved() {
        byte[] bytes = new byte[256];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) i;
        }
        assertArrayEquals(bytes, new ProjectFile(bytes).toBytes());
        byte[] changed = new ProjectFile(bytes).with("MAINVM", "a").toBytes();
        assertEquals(new String(bytes, ISO_8859_1), new String(changed, 0, bytes.length, ISO_8859_1));
    }
}
