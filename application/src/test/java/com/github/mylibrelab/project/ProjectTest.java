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
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProjectTest {

    private static final String EOL = System.lineSeparator();

    @TempDir
    Path dir;

    private String projectFile() throws IOException {
        return Files.readString(dir.resolve(Project.FILE_NAME));
    }

    private static String mainVm(final Project project) throws IOException {
        return project.getMainVm().map(VirtualMachine::getName).orElse(null);
    }

    @Test
    void directoryWithoutProjectFileHasNoProperties() throws IOException {
        Project project = Project.load(dir);
        assertFalse(Project.isProject(dir.toFile()));
        assertNull(mainVm(project));
        assertEquals(ProjectType.STANDARD, project.getType());
        assertTrue(project.getVirtualMachines().isEmpty());
        assertNull(mainVm(Project.load(dir.resolve("missing"))));
    }

    @Test
    void newProjectHasTheSameFormatAsInOlderVersions() throws IOException {
        Path directory = dir.resolve("a").resolve("b");
        Project project = Project.create(directory);
        assertTrue(Project.isProject(directory.toFile()));
        assertFalse(Project.isExecutable(directory.toFile()));
        assertEquals(0, Files.size(directory.resolve("project.myopenlab")));

        project.withMainVm("Main.vlogic").withType(ProjectType.SPS).save();
        assertEquals("MAINVM= Main.vlogic" + EOL + "PROJECTTYPE= SPS" + EOL,
                Files.readString(directory.resolve("project.myopenlab")));
        assertEquals("Main.vlogic", mainVm(Project.load(directory)));
        assertEquals(ProjectType.SPS, Project.load(directory).getType());
    }

    @Test
    void existingDirectoryIsNotOverwritten() {
        assertThrows(FileAlreadyExistsException.class, () -> Project.create(dir));
    }

    @Test
    void savingEmptyProjectCreatesTheFile() throws IOException {
        Project.load(dir).withMainVm("").withType(ProjectType.STANDARD).save();
        assertEquals("", projectFile());
    }

    @Test
    void typeIsCaseInsensitiveAndUnknownTypesArePreserved() throws IOException {
        Files.writeString(dir.resolve(Project.FILE_NAME), "PROJECTTYPE= sps\n");
        assertEquals(ProjectType.SPS, Project.load(dir).getType());

        Files.writeString(dir.resolve(Project.FILE_NAME), "PROJECTTYPE= FUTURE\n");
        Project project = Project.load(dir).withType(ProjectType.STANDARD);
        assertEquals(ProjectType.STANDARD, project.getType());
        project.save();
        assertEquals("PROJECTTYPE= FUTURE\n", projectFile());

        project.withType(ProjectType.SPS).withType(ProjectType.STANDARD).save();
        assertEquals("PROJECTTYPE= \n", projectFile());
    }

    @Test
    void virtualMachinesAreTheFilesOfTheDirectory() throws IOException {
        for (String name : List.of("b.vlogic", "A.vlogic", "c.VLOGIC", "info.xml", "vlogic", "a.vlogic.bak")) {
            Files.createFile(dir.resolve(name));
        }
        Files.createDirectory(dir.resolve("folder.vlogic"));
        Files.createFile(Files.createDirectory(dir.resolve("sub")).resolve("d.vlogic"));

        List<VirtualMachine> vms = Project.load(dir).getVirtualMachines();
        assertEquals(List.of("A.vlogic", "b.vlogic", "c.VLOGIC"),
                vms.stream().map(VirtualMachine::getName).collect(Collectors.toList()));
        assertEquals(dir.resolve("A.vlogic"), vms.get(0).getFile());
    }

    @Test
    void mainVmIsFoundIndependentOfTheCase() throws IOException {
        Project project = Project.load(dir).withMainVm("Main.vlogic");
        assertEquals("Main.vlogic", mainVm(project), "A missing file has to be reported by the caller");

        Files.createFile(dir.resolve("main.vlogic"));
        assertEquals("main.vlogic", mainVm(project));
        assertTrue(Files.exists(project.getMainVm().orElseThrow().getFile()));
    }

    @Test
    void mainVmOfSubdirectoryKeepsItsPath() throws IOException {
        Files.createFile(Files.createDirectory(dir.resolve("sub")).resolve("d.vlogic"));
        VirtualMachine vm = Project.load(dir).withMainVm("sub/d.vlogic").getMainVm().orElseThrow();
        assertEquals("sub/d.vlogic", vm.getName());
        assertTrue(Files.exists(vm.getFile()));
    }

    @Test
    void invalidMainVmIsAnIoException() throws IOException {
        Project project = Project.load(dir).withMainVm("a\0b.vlogic");
        assertThrows(IOException.class, project::getMainVm);
    }

    @Test
    void renamedMainVmStaysTheMainVm() throws IOException {
        Files.writeString(dir.resolve(Project.FILE_NAME), "MAINVM          = MAIN.vlogic\r\nFUTURE= x\r\n");
        Files.writeString(dir.resolve("Main.vlogic"), "content");
        Project project = Project.load(dir).renameVm("Main.vlogic", "Start.vlogic");
        assertEquals("Start.vlogic", mainVm(project));
        assertEquals("MAINVM          = Start.vlogic\r\nFUTURE= x\r\n", projectFile());
        assertEquals("content", Files.readString(dir.resolve("Start.vlogic")));
        assertFalse(Files.exists(dir.resolve("Main.vlogic")));
    }

    @Test
    void deletedMainVmIsRemovedFromTheProject() throws IOException {
        Files.writeString(dir.resolve(Project.FILE_NAME), "MAINVM= Main.vlogic\nPROJECTTYPE= SPS\n");
        Files.createFile(dir.resolve("Main.vlogic"));
        assertNull(mainVm(Project.load(dir).deleteVm("Main.vlogic")));
        assertEquals("MAINVM= \nPROJECTTYPE= SPS\n", projectFile());
        assertFalse(Files.exists(dir.resolve("Main.vlogic")));
    }

    @Test
    void changingOtherVmsKeepsTheProjectFile() throws IOException {
        String content = "MAINVM= Main.vlogic\n";
        Files.writeString(dir.resolve(Project.FILE_NAME), content);
        for (String name : List.of("Main.vlogic", "a.vlogic", "b.vlogic")) {
            Files.createFile(dir.resolve(name));
        }
        Project.load(dir).renameVm("a.vlogic", "c.vlogic").deleteVm("b.vlogic");
        assertEquals(content, projectFile());
        assertEquals(2, Project.load(dir).getVirtualMachines().size());
    }

    @Test
    void failedRenameChangesNothing() throws IOException {
        String content = "MAINVM= Main.vlogic\n";
        Files.writeString(dir.resolve(Project.FILE_NAME), content);
        Files.createFile(dir.resolve("Main.vlogic"));
        Files.createFile(dir.resolve("a.vlogic"));
        Project project = Project.load(dir);
        assertThrows(FileAlreadyExistsException.class, () -> project.renameVm("Main.vlogic", "a.vlogic"));
        assertThrows(IOException.class, () -> project.renameVm("Main.vlogic", "a\0.vlogic"));
        assertEquals(content, projectFile());
        assertTrue(Files.exists(dir.resolve("Main.vlogic")));
    }

    @Test
    void vmWithoutProjectFileDoesNotCreateOne() throws IOException {
        Files.createFile(dir.resolve("Main.vlogic"));
        Project.load(dir).renameVm("Main.vlogic", "a.vlogic").deleteVm("a.vlogic");
        assertFalse(Project.isProject(dir.toFile()));
    }

    @Test
    void propertiesAreImmutable() throws IOException {
        Project project = Project.load(dir);
        project.withMainVm("Main.vlogic").withType(ProjectType.SPS);
        assertNull(mainVm(project));
        assertEquals(ProjectType.STANDARD, project.getType());
    }

    @Test
    void listenersAreInformedAboutSavedChangesOnly() throws IOException {
        try (RecordingListener listener = new RecordingListener()) {
            Project project = Project.load(dir).withMainVm("Main.vlogic");
            assertEquals(List.of(), listener.getEvents());
            project.save();
            assertEquals(List.of("changed " + dir), listener.getEvents());
            Project.load(dir).withMainVm("Main.vlogic").save();
            assertEquals(List.of("changed " + dir), listener.getEvents());
        }
    }
}
