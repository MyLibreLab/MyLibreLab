package VisualLogic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ToolsCopyTest {

    @Test
    void copyDirectoryCopiesFilesIntoTargetSubdirectory(@TempDir final Path tempDir) throws IOException {
        Path srcDir = tempDir.resolve("src/Blink");
        Path nestedDir = srcDir.resolve("nested");
        Files.createDirectories(nestedDir);
        Files.writeString(srcDir.resolve("definition.def"), "CAPTION_EN=Blink", StandardCharsets.UTF_8);
        Files.writeString(srcDir.resolve("Blink.vlogic"), "vlogic-data", StandardCharsets.UTF_8);
        Files.writeString(nestedDir.resolve("extra.txt"), "nested-data", StandardCharsets.UTF_8);

        Path destDir = tempDir.resolve("dest/CircuitElements/Blink");
        Tools.copy(srcDir.toFile(), destDir.toFile());

        assertTrue(Files.isRegularFile(destDir.resolve("definition.def")));
        assertEquals("CAPTION_EN=Blink", Files.readString(destDir.resolve("definition.def"), StandardCharsets.UTF_8));
        assertEquals("vlogic-data", Files.readString(destDir.resolve("Blink.vlogic"), StandardCharsets.UTF_8));
        assertEquals("nested-data", Files.readString(destDir.resolve("nested/extra.txt"), StandardCharsets.UTF_8));

        // Overwriting an existing directory must also succeed cleanly
        Files.writeString(srcDir.resolve("Blink.vlogic"), "updated-data", StandardCharsets.UTF_8);
        Tools.copy(srcDir.toFile(), destDir.toFile());
        assertEquals("updated-data", Files.readString(destDir.resolve("Blink.vlogic"), StandardCharsets.UTF_8));
    }

    @Test
    void copySingleFileIntoExistingDirectoryUsesSourceFilename(@TempDir final Path tempDir) throws IOException {
        Path srcFile = tempDir.resolve("source/icon.gif");
        Files.createDirectories(srcFile.getParent());
        Files.writeString(srcFile, "GIF89a", StandardCharsets.UTF_8);

        Path destDir = tempDir.resolve("targetDir");
        Files.createDirectories(destDir);

        Tools.copy(srcFile.toFile(), destDir.toFile());

        Path copied = destDir.resolve("icon.gif");
        assertTrue(Files.isRegularFile(copied));
        assertEquals("GIF89a", Files.readString(copied, StandardCharsets.UTF_8));
    }
}
