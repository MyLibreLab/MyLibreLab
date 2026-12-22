package VisualLogic;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Checks the definitions of the elements delivered with the application.
 */
class ElementDefinitionsTest {

    private static final Path ELEMENTS = Path.of("..", "elements");

    private static final Pattern COMMENT = Pattern.compile("//[^\\n]*|/\\*.*?\\*/", Pattern.DOTALL);
    private static final Pattern INPUT_PIN = Pattern.compile("\\bsetPin\\(\\s*(\\d+)\\s*,[^;]*?PIN_INPUT");
    private static final Pattern OUTPUT_PIN = Pattern.compile("\\bsetPin\\(\\s*(\\d+)\\s*,[^;]*?PIN_OUTPUT");
    private static final Pattern NOTIFIED_PIN = Pattern.compile("\\bnotifyPin\\(\\s*(\\d+)\\s*\\)");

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

    /** An element which notifies its own input sends the same value to itself again and again. */
    @Test
    void noElementNotifiesItsOwnInputPin() throws IOException {
        List<String> endless = new ArrayList<>();
        List<Path> sources;
        try (Stream<Path> files = Files.walk(ELEMENTS)) {
            sources = files.filter(file -> file.toString().endsWith(".java")).collect(Collectors.toList());
        }
        for (Path source : sources) {
            String code = COMMENT.matcher(Files.readString(source, StandardCharsets.ISO_8859_1)).replaceAll("");
            Set<String> outputs = pins(OUTPUT_PIN, code);
            for (String pin : pins(NOTIFIED_PIN, code)) {
                if (pins(INPUT_PIN, code).contains(pin) && !outputs.contains(pin)) {
                    endless.add(source + " pin " + pin);
                }
            }
        }
        assertEquals(List.of(), endless);
    }

    private static Set<String> pins(Pattern pattern, String code) {
        return pattern.matcher(code).results().map(match -> match.group(1)).collect(Collectors.toSet());
    }
}
