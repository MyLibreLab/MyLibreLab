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

import java.nio.file.Path;
import java.util.function.Consumer;

import org.jetbrains.annotations.NotNull;

import com.github.mylibrelab.event.EventBus;
import com.github.mylibrelab.event.Topic;

/**
 * Gets informed about changes of projects. Subscribe it to the {@link EventBus} of {@link #TOPIC}.
 * The methods are not called on the event dispatch thread of Swing.
 */
public interface ProjectListener {

    // Not part of Topics, which would load the user interface.
    Topic<Consumer<ProjectListener>, ProjectListener> TOPIC =
            Topic.create(ProjectListener.class.getName(), Consumer::accept);

    /**
     * Called after a project has been added to the {@link OpenProjects}.
     *
     * @param directory the directory of the project.
     */
    default void projectOpened(@NotNull final Path directory) {}

    /**
     * Called after a project has been removed from the {@link OpenProjects}.
     *
     * @param directory the directory of the project. It may not exist anymore.
     */
    default void projectClosed(@NotNull final Path directory) {}

    /**
     * Called after different properties of a project have been saved.
     *
     * @param project the project with the new properties.
     */
    default void projectChanged(@NotNull final Project project) {}
}
