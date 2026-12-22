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
import java.util.ArrayList;
import java.util.List;

import com.github.mylibrelab.event.EventBus;

/**
 * Records the events of the projects.
 */
class RecordingListener implements ProjectListener, AutoCloseable {

    private final List<String> events = new ArrayList<>();

    /**
     * Subscribes to the events which are posted from now on.
     */
    RecordingListener() {
        waitForPostedEvents();
        EventBus.get(TOPIC).subscribe(this);
    }

    @Override
    public void close() {
        EventBus.get(TOPIC).unsubscribe(this);
    }

    /**
     * The events are dispatched one after another, so waiting for a new one waits for all previous
     * ones.
     */
    private static void waitForPostedEvents() {
        EventBus.get().post(() -> {
        }, true);
    }

    /**
     * Returns all events which have been posted before this call.
     */
    List<String> getEvents() {
        waitForPostedEvents();
        synchronized (events) {
            return new ArrayList<>(events);
        }
    }

    private void add(final String event) {
        synchronized (events) {
            events.add(event);
        }
    }

    @Override
    public void projectOpened(final Path directory) {
        add("opened " + directory);
    }

    @Override
    public void projectClosed(final Path directory) {
        add("closed " + directory);
    }

    @Override
    public void projectChanged(final Project project) {
        add("changed " + project.getDirectory());
    }
}
