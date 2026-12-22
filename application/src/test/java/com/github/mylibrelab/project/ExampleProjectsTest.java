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

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Checks that the projects delivered with the application, which have been created by many
 * different versions, survive.
 */
class ExampleProjectsTest {

    private static final Path EXAMPLES = Path.of("..", "elements", "VirtualMachines");

    @TempDir
    Path dir;

    static List<Path> projects() throws IOException {
        try (Stream<Path> files = Files.walk(EXAMPLES)) {
            return files.filter(file -> file.endsWith(Project.FILE_NAME)).map(Path::getParent)
                    .collect(Collectors.toList());
        }
    }

    /**
     * The algorithm older versions use to read a project file.
     */
    private static Map<String, String> readLikeOlderVersions(final Path directory) throws IOException {
        Map<String, String> result = new HashMap<>();
        try (BufferedReader input =
                new BufferedReader(new FileReader(directory.resolve("project.myopenlab").toFile()))) {
            String line;
            while ((line = input.readLine()) != null) {
                if (line.trim().length() > 0) {
                    String key = line.contains("=") ? line.substring(0, line.indexOf('=')) : "";
                    String value = line.substring(key.length()).trim().substring(1).trim();
                    result.put(key.trim().toUpperCase(Locale.ROOT), value);
                }
            }
        }
        return result;
    }

    private Project copy(final Path example) throws IOException {
        Files.copy(example.resolve(Project.FILE_NAME), dir.resolve(Project.FILE_NAME));
        return Project.load(dir);
    }

    private byte[] savedBytes() throws IOException {
        return Files.readAllBytes(dir.resolve(Project.FILE_NAME));
    }

    @Test
    void thereAreExamples() throws IOException {
        assertTrue(projects().size() > 20, projects().toString());
    }

    @ParameterizedTest
    @MethodSource("projects")
    void savingWithoutChangesKeepsTheFile(final Path example) throws IOException {
        Project project = copy(example);
        byte[] original = savedBytes();
        // The file is deleted, otherwise saving would skip the identical content.
        Files.delete(dir.resolve(Project.FILE_NAME));
        project.withType(project.getType()).save();
        assertArrayEquals(original, savedBytes());
    }

    @ParameterizedTest
    @MethodSource("projects")
    void mainVmIsReadLikeInOlderVersions(final Path example) throws IOException {
        Project project = Project.load(example);
        String expected = readLikeOlderVersions(example).getOrDefault("MAINVM", "");
        String actual = project.getMainVm().map(VirtualMachine::getName).orElse("");
        assertTrue(expected.equalsIgnoreCase(actual), expected + " != " + actual);
    }

    @ParameterizedTest
    @MethodSource("projects")
    void mainVmExists(final Path example) throws IOException {
        // The exact name is compared because older versions depend on the case on some file systems.
        String mainVm = readLikeOlderVersions(example).getOrDefault("MAINVM", "");
        List<String> names = Project.load(example).getVirtualMachines().stream().map(VirtualMachine::getName)
                .collect(Collectors.toList());
        assertTrue(mainVm.isEmpty() || names.contains(mainVm), mainVm + " is not one of " + names);
    }

    @ParameterizedTest
    @MethodSource("projects")
    void changesCanBeReadByOlderVersionsAndReverted(final Path example) throws IOException {
        Project project = copy(example);
        byte[] original = savedBytes();
        String mainVm = readLikeOlderVersions(example).getOrDefault("MAINVM", "");

        project.withMainVm("Other VM.vlogic").withType(ProjectType.SPS).save();
        assertEquals(Map.of("MAINVM", "Other VM.vlogic", "PROJECTTYPE", "SPS"), readLikeOlderVersions(dir));

        if (!mainVm.isEmpty()) {
            project.withMainVm("Other VM.vlogic").withMainVm(mainVm).save();
            assertArrayEquals(original, savedBytes());
        }
    }
}
