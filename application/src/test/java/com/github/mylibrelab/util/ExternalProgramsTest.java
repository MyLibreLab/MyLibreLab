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

package com.github.mylibrelab.util;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExternalProgramsTest {

    @TempDir
    Path dir;

    private File createProgram(final String name) throws IOException {
        File file = Files.createFile(dir.resolve(name)).toFile();
        assertTrue(file.setExecutable(true));
        return file;
    }

    @Test
    void findsProgramsByPathAndName() throws IOException {
        File program = createProgram("my editor.exe");
        assertEquals(program, ExternalPrograms.find(program.getPath(), null, null));
        String path = dir.resolve("missing") + File.pathSeparator + dir;
        assertEquals(program, ExternalPrograms.find("my editor.exe", path, null));
        assertEquals(program, ExternalPrograms.find("my editor", path, ".COM;.EXE"));
    }

    @Test
    void missingProgramsAreNotFound() {
        assertNull(ExternalPrograms.find(null, dir.toString(), null));
        assertNull(ExternalPrograms.find(" ", dir.toString(), null));
        assertNull(ExternalPrograms.find("editor", dir.toString(), ".EXE"));
        assertNull(ExternalPrograms.find(dir.resolve("editor").toString(), dir.toString(), null));
    }

    @Test
    void fileNamesWithSpacesStayOneArgument() throws IOException {
        File program = createProgram("editor");
        File file = dir.resolve("a file.html").toFile();
        assertEquals(List.of(program.getPath(), file.getAbsolutePath()), ExternalPrograms.command(program, file));
    }
}
