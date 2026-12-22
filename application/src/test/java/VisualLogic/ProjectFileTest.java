package VisualLogic;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProjectFileTest {

    @TempDir
    Path dir;

    @Test
    void directoryWithoutProjectFileHasEmptyProperties() {
        ProjectProperties properties = Tools.openProjectFile(dir.toFile());
        assertEquals("", properties.mainVM);
        assertEquals("", properties.projectType);
    }

    @Test
    void savedPropertiesAreReadAgain() throws IOException {
        ProjectProperties properties = new ProjectProperties();
        properties.mainVM = "Main VM.vlogic";
        properties.projectType = "SPS";
        Tools.saveProjectFile(dir.toFile(), properties);
        assertTrue(Files.exists(dir.resolve("project.myopenlab")));

        ProjectProperties read = Tools.openProjectFile(dir.toFile());
        assertEquals("Main VM.vlogic", read.mainVM);
        assertEquals("SPS", read.projectType);
    }
}
