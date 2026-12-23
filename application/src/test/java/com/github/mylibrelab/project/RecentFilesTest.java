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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RecentFilesTest {

    @TempDir
    Path dir;
    private Path store;

    @BeforeEach
    void setUp() {
        store = dir.resolve("recentFiles.txt");
    }

    private Path vm(final String name) throws IOException {
        return Files.writeString(dir.resolve(name), "");
    }

    @Test
    void isEmptyAtTheFirstStart() {
        assertTrue(new RecentFiles(store).getExisting().isEmpty());
    }

    @Test
    void theLastOpenedFileIsTheFirst() throws IOException {
        Path a = vm("a.vlogic");
        Path b = vm("Zähler ü.vlogic");
        RecentFiles files = new RecentFiles(store);
        files.add(a);
        files.add(b);
        files.add(a);
        assertEquals(List.of(a, b), files.getExisting());
        assertEquals(List.of(a, b), new RecentFiles(store).getExisting());
    }

    @Test
    void theSameFileIsListedOnce() throws IOException {
        Path a = vm("a.vlogic");
        RecentFiles files = new RecentFiles(store);
        files.add(a);
        files.add(dir.resolve("x").resolve("..").resolve("a.vlogic"));
        assertEquals(List.of(a), files.getExisting());
    }

    @Test
    void theNumberIsLimited() throws IOException {
        RecentFiles files = new RecentFiles(store);
        for (int i = 0; i < RecentFiles.MAXIMUM + 3; i++) {
            files.add(vm(i + ".vlogic"));
        }
        assertEquals(RecentFiles.MAXIMUM, files.getExisting().size());
        assertEquals(dir.resolve(RecentFiles.MAXIMUM + 2 + ".vlogic"), files.getExisting().get(0));
        assertEquals(RecentFiles.MAXIMUM, Files.readAllLines(store).size());
    }

    @Test
    void missingFilesAreHiddenButNotForgotten() throws IOException {
        Path a = vm("a.vlogic");
        Path b = vm("b.vlogic");
        RecentFiles files = new RecentFiles(store);
        files.add(a);
        files.add(b);
        Files.delete(b);
        assertEquals(List.of(a), new RecentFiles(store).getExisting());
        vm("b.vlogic");
        assertEquals(List.of(b, a), new RecentFiles(store).getExisting());
    }

    @Test
    void damagedLinesAreIgnored() throws IOException {
        Path a = vm("a.vlogic");
        Files.writeString(store, "\n   \n" + "bad\0name\n" + a + "\n");
        assertEquals(List.of(a), new RecentFiles(store).getExisting());
    }
}
