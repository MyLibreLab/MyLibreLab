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

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jetbrains.annotations.NotNull;

import com.github.mylibrelab.event.EventBus;

/**
 * A directory with VMs and a file describing its properties. The properties are immutable, use the
 * <code>with</code> methods and {@link #save()} to change them:
 *
 * <pre>
 * Project.load(directory).withMainVm("Main.vlogic").save();
 * </pre>
 */
public final class Project {

    /**
     * The name of the file with the properties. It marks a directory as project.
     */
    public static final String FILE_NAME = "project.myopenlab";
    /**
     * The name of the empty file which marks a project as distribution, i.e. opening it starts the
     * main VM.
     */
    public static final String EXECUTABLE_FILE_NAME = "myopenlab.executable";

    private static final EventBus<Consumer<ProjectListener>, ProjectListener> EVENT_BUS =
            EventBus.get(ProjectListener.TOPIC);

    private final Path directory;
    private final ProjectFile file;

    private Project(final Path directory, final ProjectFile file) {
        this.directory = directory;
        this.file = file;
    }

    // These methods use File because file choosers also show virtual folders, which are no valid paths.

    public static boolean isProject(@NotNull final File directory) {
        return new File(directory, FILE_NAME).exists();
    }

    public static boolean isExecutable(@NotNull final File directory) {
        return new File(directory, EXECUTABLE_FILE_NAME).exists();
    }

    /**
     * Creates the directory of a new project with an empty project file.
     *
     * @param directory the directory.
     * @return the new project.
     * @throws IOException if the directory already exists or can not be created.
     */
    @NotNull
    public static Project create(@NotNull final Path directory) throws IOException {
        Path newDirectory = directory.toAbsolutePath();
        if (newDirectory.getParent() != null) {
            Files.createDirectories(newDirectory.getParent());
        }
        Files.createDirectory(newDirectory);
        Files.createFile(newDirectory.resolve(FILE_NAME));
        return load(newDirectory);
    }

    /**
     * Loads the properties of a project.
     *
     * @param directory the directory of the project. If it has no project file, i.e. for a VM which is
     *        not part of a project, the properties are empty.
     * @return the project.
     * @throws IOException if the project file can not be read.
     */
    @NotNull
    public static Project load(@NotNull final Path directory) throws IOException {
        Path projectFile = directory.resolve(FILE_NAME);
        byte[] bytes = Files.exists(projectFile) ? Files.readAllBytes(projectFile) : new byte[0];
        return new Project(directory, new ProjectFile(bytes));
    }

    /**
     * Writes the project file unless it is up to date. Properties which are unknown to this version
     * are preserved.
     *
     * @throws IOException if the project file can not be written.
     */
    public void save() throws IOException {
        Path projectFile = directory.resolve(FILE_NAME);
        byte[] bytes = file.toBytes();
        if (Files.exists(projectFile) && Arrays.equals(bytes, Files.readAllBytes(projectFile))) {
            return;
        }
        Files.write(projectFile, bytes);
        EVENT_BUS.post(listener -> listener.projectChanged(this));
    }

    @NotNull
    public Path getDirectory() {
        return directory;
    }

    @NotNull
    public ProjectType getType() {
        return ProjectType.fromId(file.get(ProjectFile.PROJECT_TYPE));
    }

    @NotNull
    public Project withType(@NotNull final ProjectType type) {
        return type == getType() ? this
                : new Project(directory, file.with(ProjectFile.PROJECT_TYPE, type.getId()));
    }

    /**
     * Returns the VM which is started if the project is executed.
     *
     * @return the main VM or nothing if none is configured. The file does not necessarily exist.
     * @throws IOException if the VMs of the project can not be determined.
     */
    @NotNull
    public Optional<VirtualMachine> getMainVm() throws IOException {
        String name = file.get(ProjectFile.MAIN_VM);
        if (name.isEmpty()) {
            return Optional.empty();
        }
        try {
            VirtualMachine configured = new VirtualMachine(directory, name);
            List<VirtualMachine> virtualMachines = getVirtualMachines();
            if (virtualMachines.contains(configured)) {
                return Optional.of(virtualMachines.get(virtualMachines.indexOf(configured)));
            }
            // The project may have been created on an operating system which ignores the case.
            return Optional.of(virtualMachines.stream().filter(vm -> vm.getName().equalsIgnoreCase(name)).findFirst()
                    .orElse(configured));
        } catch (final InvalidPathException e) {
            throw new IOException("The main VM of " + directory + " is invalid: " + name, e);
        }
    }

    /**
     * Changes the main VM.
     *
     * @param name the {@link VirtualMachine#getName() name} of the VM or an empty text for none.
     * @return the changed project.
     */
    @NotNull
    public Project withMainVm(@NotNull final String name) {
        return new Project(directory, file.with(ProjectFile.MAIN_VM, name));
    }

    /**
     * Renames the file of a VM. If it is the main VM the project file is updated.
     *
     * @param name the current {@link VirtualMachine#getName() name} of the VM.
     * @param newName the new name.
     * @return the project after the change.
     * @throws IOException if the file can not be renamed, e.g. because the new name is already used, or
     *         the project file can not be written.
     */
    @NotNull
    public Project renameVm(@NotNull final String name, @NotNull final String newName) throws IOException {
        boolean isMainVm = isMainVm(name);
        Files.move(resolve(name), resolve(newName));
        return isMainVm ? saveMainVm(newName) : this;
    }

    /**
     * Deletes the file of a VM. If it is the main VM the project has none afterwards.
     *
     * @param name the {@link VirtualMachine#getName() name} of the VM.
     * @return the project after the change.
     * @throws IOException if the file can not be deleted or the project file can not be written.
     */
    @NotNull
    public Project deleteVm(@NotNull final String name) throws IOException {
        boolean isMainVm = isMainVm(name);
        Files.delete(resolve(name));
        return isMainVm ? saveMainVm("") : this;
    }

    private boolean isMainVm(final String name) throws IOException {
        Path vm = resolve(name);
        return getMainVm().filter(mainVm -> mainVm.getFile().equals(vm)).isPresent();
    }

    private Project saveMainVm(final String name) throws IOException {
        Project project = withMainVm(name);
        project.save();
        return project;
    }

    private Path resolve(final String name) throws IOException {
        try {
            return directory.resolve(name);
        } catch (final InvalidPathException e) {
            throw new IOException("Invalid name of a VM: " + name, e);
        }
    }

    /**
     * Returns the VMs which are located directly in the directory of the project. The ones of
     * subdirectories are parts of other VMs or belong to nested projects.
     *
     * @return the current VMs sorted by their name.
     * @throws IOException if the directory can not be read.
     */
    @NotNull
    public List<VirtualMachine> getVirtualMachines() throws IOException {
        try (Stream<Path> files = Files.list(directory)) {
            return files.filter(VirtualMachine::isVirtualMachine)
                    .map(vm -> new VirtualMachine(directory, vm.getFileName().toString()))
                    .sorted(Comparator.comparing(VirtualMachine::getName, String.CASE_INSENSITIVE_ORDER))
                    .collect(Collectors.toList());
        }
    }

    @Override
    public String toString() {
        return directory.toString();
    }
}
