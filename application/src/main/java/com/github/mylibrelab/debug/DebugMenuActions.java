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

package com.github.mylibrelab.debug;

import java.awt.Component;

import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPopupMenu;

import VisualLogic.Basis;
import VisualLogic.Draht;
import VisualLogic.Element;
import VisualLogic.VMObject;

/**
 * Shared Swing menu actions and dialogs for toggling breakpoints and live wire probes from
 * edit-mode, run-mode, and main-menu surfaces.
 */
public final class DebugMenuActions {

    private DebugMenuActions() {}

    public static void toggleElementBreakpoint(final VMObject vm, final Element element) {
        if (!isCircuitDiagram(vm) || element == null) {
            return;
        }
        vm.owner.getDebugSession().toggleElementBreakpoint(WireKey.scopeOf(vm), element.getID());
        vm.repaint();
    }

    public static void promptElementCondition(final VMObject vm, final Element element) {
        if (!isCircuitDiagram(vm) || element == null) {
            return;
        }
        DebugSession session = vm.owner.getDebugSession();
        int scope = WireKey.scopeOf(vm);
        Breakpoint existing = session.getElementBreakpoint(scope, element.getID());
        String initial = existing == null ? "" : existing.getConditionText();
        String input = promptConditionDialog(vm, "Element Breakpoint Condition", initial);
        if (input != null) {
            session.setElementBreakpoint(scope, element.getID(), input);
            vm.repaint();
        }
    }

    public static void toggleWireProbe(final VMObject vm, final Draht draht) {
        if (!isCircuitDiagram(vm) || draht == null) {
            return;
        }
        vm.owner.getDebugSession().toggleProbe(WireKey.of(draht));
        vm.repaint();
    }

    public static void toggleWireBreakpoint(final VMObject vm, final Draht draht) {
        if (!isCircuitDiagram(vm) || draht == null) {
            return;
        }
        vm.owner.getDebugSession().toggleWireBreakpoint(WireKey.of(draht));
        vm.repaint();
    }

    public static void promptWireCondition(final VMObject vm, final Draht draht) {
        if (!isCircuitDiagram(vm) || draht == null) {
            return;
        }
        DebugSession session = vm.owner.getDebugSession();
        WireKey key = WireKey.of(draht);
        Breakpoint existing = session.getWireBreakpoint(key);
        String initial = existing == null ? "" : existing.getConditionText();
        String input = promptConditionDialog(vm, "Wire Breakpoint Condition", initial);
        if (input != null) {
            session.setWireBreakpoint(key, input);
            vm.repaint();
        }
    }

    public static void clearAll(final Basis basis) {
        if (basis == null) {
            return;
        }
        basis.getDebugSession().clearAll();
        if (basis.getCircuitBasis() != null) {
            basis.getCircuitBasis().repaint();
        }
    }

    /**
     * Shows a live context menu for a wire while the VM is running or paused.
     */
    public static void showLiveWirePopup(final VMObject vm, final Draht draht, final int x, final int y) {
        if (!isCircuitDiagram(vm) || draht == null) {
            return;
        }
        DebugSession session = vm.owner.getDebugSession();
        WireKey key = WireKey.of(draht);
        JPopupMenu menu = new JPopupMenu();

        JMenuItem probeItem = new JMenuItem(session.hasProbe(key) ? "Remove Live Probe" : "Attach Live Probe");
        probeItem.addActionListener(e -> toggleWireProbe(vm, draht));
        menu.add(probeItem);

        JMenuItem bpItem = new JMenuItem(
                session.getWireBreakpoint(key) != null ? "Remove Wire Breakpoint" : "Add Wire Breakpoint");
        bpItem.addActionListener(e -> toggleWireBreakpoint(vm, draht));
        menu.add(bpItem);

        JMenuItem condItem = new JMenuItem("Set Conditional Wire Breakpoint...");
        condItem.addActionListener(e -> promptWireCondition(vm, draht));
        menu.add(condItem);

        menu.show(vm, x, y);
    }

    /**
     * Shows a live context menu for an element on the circuit diagram while the VM is running or
     * paused.
     */
    public static void showLiveElementPopup(final VMObject vm, final Element element, final int x, final int y) {
        if (!isCircuitDiagram(vm) || element == null) {
            return;
        }
        DebugSession session = vm.owner.getDebugSession();
        int scope = WireKey.scopeOf(vm);
        JPopupMenu menu = new JPopupMenu();

        JMenuItem bpItem = new JMenuItem(
                session.getElementBreakpoint(scope, element.getID()) != null
                        ? "Remove Breakpoint (F9)"
                        : "Add Breakpoint (F9)");
        bpItem.addActionListener(e -> toggleElementBreakpoint(vm, element));
        menu.add(bpItem);

        JMenuItem condItem = new JMenuItem("Set Conditional Breakpoint...");
        condItem.addActionListener(e -> promptElementCondition(vm, element));
        menu.add(condItem);

        menu.show(vm, x, y);
    }

    private static boolean isCircuitDiagram(final VMObject vm) {
        return vm != null && vm.owner != null && vm == vm.owner.getCircuitBasis();
    }

    private static String promptConditionDialog(final Component parent, final String title, final String initial) {
        Object result = JOptionPane.showInputDialog(parent,
                "Breakpoint condition:\n" + Breakpoint.SYNTAX_HELP,
                title, JOptionPane.PLAIN_MESSAGE, null, null, initial);
        return result == null ? null : result.toString();
    }
}
