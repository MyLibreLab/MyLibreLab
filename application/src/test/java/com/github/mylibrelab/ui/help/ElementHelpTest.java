package com.github.mylibrelab.ui.help;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Checks the help pages of the elements delivered with the application.
 */
class ElementHelpTest {

    private static final Path ELEMENTS = Path.of("..", "elements");

    private static final Pattern PICTURE = Pattern.compile("<img\\s[^>]*?src=\"([^\"]*)\"");

    @Test
    void thePicturesOfEveryHelpPageExist() throws IOException {
        List<Path> pages = pages();
        assertFalse(pages.isEmpty());

        List<String> missing = new ArrayList<>();
        for (Path page : pages) {
            Matcher picture = PICTURE.matcher(Files.readString(page, StandardCharsets.ISO_8859_1));
            while (picture.find()) {
                if (!Files.isRegularFile(page.resolveSibling(picture.group(1)))) {
                    missing.add(page + ": " + picture.group(1));
                }
            }
        }
        assertEquals(List.of(), missing);
    }

    /** The paths of elements start with a separator, like in a diagram. */
    @Test
    void everyHelpPageIsFoundFromThePathOfItsElement() throws IOException {
        String elementsDirectory = ELEMENTS.toAbsolutePath().toString();
        for (Path page : pages()) {
            Path element = page.getParent().getParent();
            String directory = ElementHelp.directory(elementsDirectory, "/" + ELEMENTS.relativize(element));

            assertTrue(ElementHelp.find(directory).isPresent(), directory);
        }
    }

    private static List<Path> pages() throws IOException {
        try (Stream<Path> files = Files.walk(ELEMENTS)) {
            return files.filter(file -> file.endsWith(Path.of("doc_en", "index.html"))).collect(Collectors.toList());
        }
    }

    @Test
    void aNewPageBelongsIntoTheElementDirectory(@TempDir Path directory) {
        assertEquals(directory.resolve("doc_en/index.html").toFile(),
                ElementHelp.findOrDefault(directory.toString()));
    }
}
