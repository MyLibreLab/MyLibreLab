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

package com.github.mylibrelab.ui.palette;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.dnd.DragSource;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.github.weisj.darklaf.LafManager;
import com.github.weisj.darklaf.theme.IntelliJTheme;

class ElementPaletteViewTest {

    private static final String NUMERICS = PaletteCatalog.CIRCUIT + "/Numerik";

    private final List<String> added = new ArrayList<>();
    private final List<String> dragged = new ArrayList<>();
    private PaletteList list;
    /** The index of the first element, the categories are in front of it. */
    private int element;

    @BeforeEach
    void showElements() throws Exception {
        CountDownLatch loaded = new CountDownLatch(2);
        SwingUtilities.invokeAndWait(() -> LafManager.install(new IntelliJTheme()));
        ElementPaletteModule module = new ElementPaletteModule("../elements", new ElementPaletteModule.Handler() {
            @Override
            public void startAdding(@NotNull final PaletteEntry element) {
                added.add(element.getId());
            }

            @Override
            public void insert(@NotNull final PaletteEntry element) {
                added.add(element.getId());
            }

            @Override
            public void manage(@NotNull final PaletteEntry category) {
                // Not needed here.
            }
        });
        SwingUtilities.invokeAndWait(() -> {
            module.addListener(loaded::countDown);
            module.preload();
        });
        assertTrue(loaded.await(60, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> {
            module.show(PaletteCatalog.CIRCUIT);
            module.open(PaletteCatalog.find(module.getRoot(), NUMERICS));
            list = find(new ElementPaletteView(module));
            list.setSize(300, 2000);
            list.doLayout();
            list.setTransferHandler(new Recorder(list.getTransferHandler()));
            element = IntStream.range(0, list.getModel().getSize())
                    .filter(i -> !list.getModel().getElementAt(i).isCategory()).findFirst().orElseThrow();
        });
    }

    /** Notes what is dragged, because there is no real drag and drop without a screen. */
    private final class Recorder extends TransferHandler {

        private final transient TransferHandler original;

        private Recorder(final TransferHandler original) {
            this.original = original;
        }

        @Override
        public int getSourceActions(final JComponent c) {
            return original.getSourceActions(c);
        }

        @Override
        public void exportAsDrag(final JComponent c, final InputEvent e, final int action) {
            assertEquals(COPY, action & original.getSourceActions(c));
            dragged.add(list.getSelectedValue().getId());
        }
    }

    private static PaletteList find(final Container container) {
        for (Component component : container.getComponents()) {
            if (component instanceof PaletteList) {
                return (PaletteList) component;
            }
            PaletteList found = component instanceof Container ? find((Container) component) : null;
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private void send(final int id, final Point point) {
        boolean down = id == MouseEvent.MOUSE_PRESSED || id == MouseEvent.MOUSE_DRAGGED;
        list.dispatchEvent(new MouseEvent(list, id, System.currentTimeMillis(),
                down ? InputEvent.BUTTON1_DOWN_MASK : 0, point.x, point.y, 1, false,
                id == MouseEvent.MOUSE_DRAGGED ? MouseEvent.NOBUTTON : MouseEvent.BUTTON1));
    }

    /** Presses the button near the right edge of an entry, moves the mouse and releases the button. */
    private String drag(final int index, final int distance) {
        Rectangle cell = list.getCellBounds(index, index);
        Point start = new Point(cell.x + cell.width - 2, cell.y + cell.height / 2);
        send(MouseEvent.MOUSE_PRESSED, start);
        for (int x = 1; x <= distance; x++) {
            send(MouseEvent.MOUSE_DRAGGED, new Point(start.x + x, start.y));
        }
        send(MouseEvent.MOUSE_RELEASED, new Point(start.x + distance, start.y));
        return list.getModel().getElementAt(index).getId();
    }

    @Test
    void dragsThePressedElement() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int far = DragSource.getDragThreshold() + 20;
            // The mouse is above the next entry when the drag starts.
            String first = drag(element, far);
            String second = drag(element + 1, far);
            assertEquals(List.of(first, second), dragged);
            assertTrue(added.isEmpty());
        });
    }

    @Test
    void smallMovementsAreNoDrag() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            drag(element, DragSource.getDragThreshold());
            assertTrue(dragged.isEmpty());
            // The button is not pressed any more.
            Rectangle cell = list.getCellBounds(element, element);
            send(MouseEvent.MOUSE_DRAGGED, new Point(cell.x + cell.width + 50, cell.y + cell.height / 2));
            assertTrue(dragged.isEmpty());
        });
    }

    @Test
    void categoriesAreNotDragged() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            assertTrue(list.getModel().getElementAt(0).isCategory());
            drag(0, DragSource.getDragThreshold() + 20);
            assertTrue(dragged.isEmpty());
        });
    }

    @Test
    void clicksStillAddElements() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            String id = drag(element, 0);
            Rectangle cell = list.getCellBounds(element, element);
            send(MouseEvent.MOUSE_CLICKED, new Point(cell.x + cell.width / 2, cell.y + cell.height / 2));
            assertEquals(List.of(id), added);
            assertTrue(dragged.isEmpty());
        });
    }
}
