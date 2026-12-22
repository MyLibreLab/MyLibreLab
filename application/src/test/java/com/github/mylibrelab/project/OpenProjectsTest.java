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

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OpenProjectsTest {

    private static final String EOL = System.lineSeparator();

    @TempDir
    Path dir;

    @Test
    void projectsAreSortedAndUnique() {
        OpenProjects projects = new OpenProjects();
        assertTrue(projects.open(dir.resolve("c")));
        assertTrue(projects.open(dir.resolve("a")));
        assertTrue(projects.open(dir.resolve("b")));
        assertFalse(projects.open(dir.resolve("b").resolve("..").resolve("a")));
        assertEquals(List.of(dir.resolve("a"), dir.resolve("b"), dir.resolve("c")), projects.getDirectories());
    }

    @Test
    void everyProjectCanBeClosed() {
        // The order used to matter as the list was searched without being sorted.
        OpenProjects projects = new OpenProjects();
        for (String name : List.of("c", "a", "b")) {
            projects.open(dir.resolve(name));
        }
        for (String name : List.of("c", "a", "b")) {
            assertTrue(projects.close(dir.resolve(name)), name);
            assertFalse(projects.close(dir.resolve(name)), name);
        }
        assertEquals(List.of(), projects.getDirectories());
    }

    @Test
    void listenersAreInformed() {
        try (RecordingListener listener = new RecordingListener()) {
            OpenProjects projects = new OpenProjects();
            Path project = dir.resolve("a");
            projects.close(project);
            projects.open(project);
            projects.open(project);
            projects.close(project);
            assertEquals(List.of("opened " + project, "closed " + project), listener.getEvents());
        }
    }

    @Test
    void fileKeepsItsFormat() throws IOException {
        Path file = dir.resolve("projects.file");
        assertEquals(List.of(), OpenProjects.load(file).getDirectories());

        // Written by an older version, i.e. using the default charset.
        String content = dir.resolve("A 1") + EOL + dir.resolve("\u00dcbung") + EOL;
        Files.write(file, content.getBytes());
        OpenProjects projects = OpenProjects.load(file);
        assertEquals(List.of(dir.resolve("A 1"), dir.resolve("\u00dcbung")), projects.getDirectories());

        Path copy = dir.resolve("copy.file");
        projects.save(copy);
        assertArrayEquals(Files.readAllBytes(file), Files.readAllBytes(copy));
    }

    @Test
    void invalidLinesAreIgnored() throws IOException {
        Path file = dir.resolve("projects.file");
        Files.writeString(file, "\n\0invalid\n \n" + dir.resolve("a") + "\n");
        assertEquals(List.of(dir.resolve("a")), OpenProjects.load(file).getDirectories());
    }
}
