package SimpleFileSystem;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileSystemInputErrorTest {

    @TempDir
    Path dir;

    @Test
    void missingFilesAreReportedByName() {
        String file = dir.resolve("missing.vlogic").toString();
        UncheckedIOException e = assertThrows(UncheckedIOException.class, () -> new FileSystemInput(file));
        assertTrue(e.getMessage().contains(file), e.getMessage());
    }

    @Test
    void damagedFilesAreReportedAndClosed() throws IOException {
        Path file = Files.write(dir.resolve("damaged.vlogic"), new byte[] {0, 0, 0});
        assertThrows(UncheckedIOException.class, () -> new FileSystemInput(file.toString()));
        // Fails on Windows if the file is still open
        Files.delete(file);
    }
}
