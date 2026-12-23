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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.jetbrains.annotations.NotNull;

import com.github.mylibrelab.project.RecentFiles;
import com.github.mylibrelab.resources.Resources;
import com.github.mylibrelab.ui.module.DefaultApplicationModule;

/**
 * Is shown as long as no virtual machine is open and helps to find the first step.
 */
public class StartPageModule extends DefaultApplicationModule {

    /** What the user can do. */
    public interface Handler {

        void createProject();

        void openProject();

        void openFile(@NotNull Path file);

        void openLink(@NotNull String url);
    }

    private final Handler handler;
    private final RecentFiles recentFiles;
    private final Path examples;
    private Runnable listener = () -> {
    };

    /**
     * @param handler does what the user has chosen.
     * @param recentFiles the last opened virtual machines.
     * @param examples the directory with all examples.
     */
    public StartPageModule(@NotNull final Handler handler, @NotNull final RecentFiles recentFiles,
            @NotNull final Path examples) {
        super(Resources.getResourceText("start.title"));
        this.handler = handler;
        this.recentFiles = recentFiles;
        this.examples = examples;
    }

    @NotNull
    Handler getHandler() {
        return handler;
    }

    @NotNull
    List<Path> getRecentFiles() {
        return recentFiles.getExisting();
    }

    /**
     * Remembers a file for the next time.
     */
    public void addRecentFile(@NotNull final Path file) {
        recentFiles.add(file);
        listener.run();
    }

    void setListener(@NotNull final Runnable listener) {
        this.listener = listener;
    }

    /** Whether the file of an example exists. */
    boolean exists(@NotNull final ExampleTopic.Example example) {
        return Files.isRegularFile(getFile(example));
    }

    @NotNull
    Path getFile(@NotNull final ExampleTopic.Example example) {
        return examples.resolve(example.getPath());
    }
}
