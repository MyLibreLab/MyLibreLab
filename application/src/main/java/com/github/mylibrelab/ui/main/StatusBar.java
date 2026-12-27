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

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.util.function.UnaryOperator;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;

import org.jetbrains.annotations.NotNull;

import com.github.mylibrelab.resources.Resources;
import com.github.mylibrelab.ui.ThemeColors;

/**
 * Shows the state of the current virtual machine, what the user can do next and tasks in the
 * background.
 */
public class StatusBar extends JPanel {

    private static final int GAP = 8;
    private static final int PADDING = 3;
    private static final int STATE_WIDTH = 130;
    private static final int PROGRESS_WIDTH = 160;

    /** The state of a virtual machine. Each one has its own shape, not only its own colour. */
    public enum State {

        NO_VM("status.noVm", ThemeColors::secondaryText),
        STOPPED("status.stopped", ThemeColors::secondaryText),
        RUNNING("status.running", ThemeColors::success),
        DEBUGGING("status.debugging", ThemeColors::accent),
        PAUSED("status.paused", ThemeColors::warning);

        private final String key;
        private final transient UnaryOperator<Color> color;

        State(final String key, final UnaryOperator<Color> color) {
            this.key = key;
            this.color = color;
        }
    }

    /** Callbacks invoked when the user clicks the zoom buttons in the status bar. */
    public interface ZoomHandler {
        void zoomOut();

        void resetZoom();

        void zoomIn();

        void fitToWindow();
    }

    private final JLabel stateLabel = new JLabel() {
        @Override
        public Dimension getPreferredSize() {
            return new Dimension(STATE_WIDTH, super.getPreferredSize().height);
        }
    };
    private final JLabel hint = new JLabel();
    private final JProgressBar progress = new JProgressBar();
    private final JPanel zoomPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
    private final JButton zoomOutButton = compactButton("-", "Zoom out (Ctrl+-)");
    private final JButton zoomResetButton = compactButton("100%", "Reset zoom to 100% (Ctrl+0)");
    private final JButton zoomInButton = compactButton("+", "Zoom in (Ctrl++)");
    private final JButton zoomFitButton = compactButton("Fit", "Fit diagram to window (Ctrl+1)");
    private ZoomHandler zoomHandler;
    private State state = State.NO_VM;
    private String hintText = "";
    private String task = "";

    /**
     * Creates the status bar.
     */
    public StatusBar() {
        super(new BorderLayout(2 * GAP, 0));
        stateLabel.setIcon(new StateIcon());
        stateLabel.setIconTextGap(GAP);
        progress.setIndeterminate(true);
        progress.setPreferredSize(new Dimension(PROGRESS_WIDTH, progress.getPreferredSize().height));
        progress.setVisible(false);

        zoomPanel.setOpaque(false);
        zoomOutButton.addActionListener(e -> {
            if (zoomHandler != null) {
                zoomHandler.zoomOut();
            }
        });
        zoomResetButton.addActionListener(e -> {
            if (zoomHandler != null) {
                zoomHandler.resetZoom();
            }
        });
        zoomInButton.addActionListener(e -> {
            if (zoomHandler != null) {
                zoomHandler.zoomIn();
            }
        });
        zoomFitButton.addActionListener(e -> {
            if (zoomHandler != null) {
                zoomHandler.fitToWindow();
            }
        });
        zoomPanel.add(zoomOutButton);
        zoomPanel.add(zoomResetButton);
        zoomPanel.add(zoomInButton);
        zoomPanel.add(zoomFitButton);
        zoomPanel.setVisible(false);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, GAP, 0));
        right.setOpaque(false);
        right.add(progress);
        right.add(zoomPanel);

        add(stateLabel, BorderLayout.WEST);
        add(hint, BorderLayout.CENTER);
        add(right, BorderLayout.EAST);
        update();
    }

    private static JButton compactButton(final String text, final String tooltip) {
        JButton button = new JButton(text);
        button.setToolTipText(tooltip);
        button.setFocusable(false);
        button.setMargin(new Insets(1, 6, 1, 6));
        return button;
    }

    public void setZoomHandler(final ZoomHandler handler) {
        this.zoomHandler = handler;
    }

    public void setZoomControlsVisible(final boolean visible) {
        zoomPanel.setVisible(visible);
    }

    public void setZoomPercent(final int percent) {
        zoomResetButton.setText(percent + "%");
    }

    public String getZoomText() {
        return zoomResetButton.getText();
    }

    // The super constructor calls this method before the fields are set.
    @SuppressWarnings("java:S2589")
    @Override
    public void updateUI() {
        super.updateUI();
        setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, ThemeColors.border()),
                BorderFactory.createEmptyBorder(PADDING, GAP, PADDING, GAP)));
        if (hint != null) {
            update();
        }
    }

    private void update() {
        stateLabel.setText(Resources.getString(state.key));
        stateLabel.setForeground(state.color.apply(ThemeColors.background()));
        hint.setText(task.isEmpty() ? hintText : task);
        hint.setForeground(ThemeColors.secondaryText(ThemeColors.background()));
        repaint();
    }

    /**
     * @param state the state of the current virtual machine.
     */
    public void setState(@NotNull final State state) {
        if (this.state != state) {
            this.state = state;
            update();
        }
    }

    @NotNull
    public State getState() {
        return state;
    }

    /**
     * @param text what the user can do next.
     */
    public void setHint(@NotNull final String text) {
        if (!hintText.equals(text)) {
            hintText = text;
            update();
        }
    }

    @NotNull
    public String getHint() {
        return hintText;
    }

    /**
     * Shows that something is done in the background.
     *
     * @param text what is done or an empty text as soon as it is finished.
     */
    public void setTask(@NotNull final String text) {
        task = text;
        progress.setVisible(!text.isEmpty());
        update();
    }

    private final class StateIcon implements Icon {

        private static final int SIZE = 10;

        @Override
        public void paintIcon(final Component c, final Graphics g, final int x, final int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(c.getForeground());
            g2.translate(x, y);
            switch (state) {
                case RUNNING:
                    g2.fillPolygon(new int[] {1, SIZE, 1}, new int[] {0, SIZE / 2, SIZE}, 3);
                    break;
                case DEBUGGING:
                    g2.fillOval(0, 0, SIZE, SIZE);
                    break;
                case PAUSED:
                    g2.fillRect(1, 0, 3, SIZE);
                    g2.fillRect(SIZE - 4, 0, 3, SIZE);
                    break;
                case STOPPED:
                    g2.fillRect(1, 1, SIZE - 2, SIZE - 2);
                    break;
                default:
                    g2.drawOval(1, 1, SIZE - 2, SIZE - 2);
                    break;
            }
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return SIZE;
        }

        @Override
        public int getIconHeight() {
            return getIconWidth();
        }
    }
}
