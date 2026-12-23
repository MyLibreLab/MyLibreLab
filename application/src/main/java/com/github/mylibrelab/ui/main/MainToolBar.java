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

import java.awt.Dimension;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import com.github.mylibrelab.ui.ThemeColors;
import com.github.mylibrelab.ui.icons.Icons;

/**
 * The tool bar of the main window. The buttons are in groups, the most important ones have a text.
 */
public class MainToolBar extends JToolBar {

    private static final int GAP = 4;
    private static final int BUTTON_SIZE = 32;
    private static final int ICON_SIZE = 20;

    /**
     * Creates an empty tool bar.
     */
    public MainToolBar() {
        setFloatable(false);
        setRollover(true);
    }

    @Override
    public void updateUI() {
        super.updateUI();
        setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, ThemeColors.border()),
                BorderFactory.createEmptyBorder(GAP, GAP, GAP, GAP)));
    }

    /**
     * Starts a new group of buttons.
     */
    public void addGroup() {
        addSeparator(new Dimension(3 * GAP, BUTTON_SIZE - GAP));
    }

    /**
     * Adds a button.
     *
     * @param button the button with an icon of {@link Icons} and a tool tip.
     * @param shortcut the shortcut of the same menu item, it is added to the tool tip.
     */
    public void addButton(@NotNull final AbstractButton button, @Nullable final KeyStroke shortcut) {
        Icons.install(button, button.getIcon(), ICON_SIZE);
        Dimension size = new Dimension(BUTTON_SIZE, BUTTON_SIZE);
        button.setPreferredSize(size);
        button.setMinimumSize(size);
        button.setMaximumSize(size);
        String description = button.getToolTipText();
        button.getAccessibleContext().setAccessibleName(description);
        if (shortcut != null) {
            button.setToolTipText(description + " (" + toText(shortcut) + ")");
        }
        add(button);
    }

    /**
     * Adds a button whose text is visible.
     */
    public void addTextButton(@NotNull final AbstractButton button, @NotNull final String text,
            @Nullable final KeyStroke shortcut) {
        addButton(button, shortcut);
        button.setText(text);
        button.setIconTextGap(GAP);
        button.setPreferredSize(null);
        button.setMinimumSize(null);
        button.setMaximumSize(null);
        Dimension size = new Dimension(button.getPreferredSize().width + 2 * GAP, BUTTON_SIZE);
        button.setPreferredSize(size);
        button.setMaximumSize(size);
    }

    /**
     * Adds an input field with a label.
     */
    public void addField(@NotNull final JLabel label, @NotNull final JComponent field) {
        label.setLabelFor(field);
        add(Box.createHorizontalStrut(GAP));
        add(label);
        add(Box.createHorizontalStrut(GAP));
        field.setMaximumSize(field.getPreferredSize());
        add(field);
    }

    @NotNull
    static String toText(@NotNull final KeyStroke shortcut) {
        String modifiers = java.awt.event.InputEvent.getModifiersExText(shortcut.getModifiers());
        String key = java.awt.event.KeyEvent.getKeyText(shortcut.getKeyCode());
        return modifiers.isEmpty() ? key : modifiers + "+" + key;
    }
}
