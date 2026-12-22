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

package com.github.mylibrelab.ui.main;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.github.mylibrelab.ui.main.ExampleTopic.Example;

class ExampleTopicTest {

    private static final Path EXAMPLES = Path.of("..", "elements", "VirtualMachines");
    /** Elements which make a sound or need a device, a network or a camera. */
    private static final List<String> UNSUITABLE = List.of("playsound", "playfromfile", "tongenerator",
            "soundgenerator",
            "audioin", "beep", "firmata", "rs232", "serial", "k8055", "k8047", "compulab", "raspberry", "socket",
            "webcam");

    private static Stream<Example> examples() {
        return ExampleTopic.load().stream().flatMap(topic -> topic.getExamples().stream());
    }

    @Test
    void everyTopicHasExamples() {
        assertFalse(ExampleTopic.load().isEmpty());
        for (ExampleTopic topic : ExampleTopic.load()) {
            assertFalse(topic.getExamples().isEmpty(), topic.getName());
        }
    }

    @Test
    void allExamplesExistWithTheExactName() throws IOException {
        List<String> missing = new ArrayList<>();
        for (Example example : examples().collect(Collectors.toList())) {
            Path file = EXAMPLES.resolve(example.getPath());
            // The case matters on other file systems.
            if (!Files.isRegularFile(file)
                    || !file.toRealPath().toString().replace('\\', '/').endsWith(example.getPath())) {
                missing.add(example.getPath());
            }
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void noExampleNeedsHardwareOrMakesASound() throws IOException {
        List<String> found = new ArrayList<>();
        for (Example example : examples().collect(Collectors.toList())) {
            String content = Files.readString(EXAMPLES.resolve(example.getPath()), StandardCharsets.ISO_8859_1)
                    .replace("\0", "").toLowerCase(Locale.ROOT);
            UNSUITABLE.stream().filter(content::contains).forEach(word -> found.add(example.getName() + ": " + word));
        }
        assertEquals(List.of(), found);
    }
}
