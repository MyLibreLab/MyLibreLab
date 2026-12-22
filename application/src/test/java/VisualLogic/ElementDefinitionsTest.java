package VisualLogic;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Checks the definitions of the elements delivered with the application.
 */
class ElementDefinitionsTest {

    private static final Path ELEMENTS = Path.of("..", "elements");

    @TempDir
    Path dir;

    private static List<Path> elements() throws IOException {
        try (Stream<Path> files = Files.walk(ELEMENTS)) {
            return files.filter(file -> file.endsWith("definition.def")).map(Path::getParent)
                    .collect(Collectors.toList());
        }
    }

    @Test
    void theVmOfEveryElementExists() throws IOException {
        List<String> missing = elements().stream().filter(element -> {
            String vm = Tools.getProertiesFromDefinitionFile(element.toFile()).vm;
            return !vm.isEmpty() && !Files.exists(element.resolve(vm));
        }).map(Path::toString).collect(Collectors.toList());
        assertEquals(List.of(), missing);
    }

    @Test
    void captionsAreReadIndependentlyOfTheDefaultCharset() throws IOException {
        // The first byte of all accented letters in UTF-8, if it is read as a single character.
        List<String> garbled = elements().stream().filter(element -> {
            DFProperties definition = Tools.getProertiesFromDefinitionFile(element.toFile());
            return (definition.captionEN + definition.captionES + definition.captionDE).contains("\u00C3");
        }).map(Path::toString).collect(Collectors.toList());
        assertEquals(List.of(), garbled);
    }

    @Test
    void savedDefinitionsCanBeRead() {
        DFProperties definition = new DFProperties();
        definition.captionEN = "Fotocélula Ω";
        definition.vm = "Objeto móvil.vlogic";
        Tools.saveDefinitionFile(dir.toFile(), definition);

        DFProperties saved = Tools.getProertiesFromDefinitionFile(dir.toFile());
        assertEquals(definition.captionEN, saved.captionEN);
        assertEquals(definition.vm, saved.vm);
    }
}
