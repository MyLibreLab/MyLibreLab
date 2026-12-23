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

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Component;
import java.awt.Container;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.github.mylibrelab.project.RecentFiles;
import com.github.mylibrelab.resources.ProjectLinks;
import com.github.mylibrelab.resources.Resources;

class StartPageViewTest {

    private final List<String> opened = new ArrayList<>();

    private final StartPageModule.Handler handler = new StartPageModule.Handler() {
        @Override
        public void createProject() {
            fail();
        }

        @Override
        public void openProject() {
            fail();
        }

        @Override
        public void openFile(@NotNull final Path file) {
            fail();
        }

        @Override
        public void openLink(@NotNull final String url) {
            opened.add(url);
        }
    };

    private static JButton findButton(final Container container, final String text) {
        for (Component component : container.getComponents()) {
            if (component instanceof JButton && text.equals(component.getAccessibleContext().getAccessibleName())) {
                return (JButton) component;
            }
            JButton found = component instanceof Container ? findButton((Container) component, text) : null;
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    @Test
    void userDocumentationIsTheFirstLink(@TempDir final Path directory) {
        StartPageView view = new StartPageView(
                new StartPageModule(handler, new RecentFiles(directory.resolve("recent.txt")), Path.of("examples")));
        JButton documentation = findButton(view, Resources.getString("start.documentation"));
        assertNotNull(documentation);
        assertSame(documentation, documentation.getParent().getComponent(0));
        documentation.doClick();
        assertEquals(List.of(ProjectLinks.USER_DOCUMENTATION), opened);
    }
}
