/*
 * Copyright (C) 2026 MyLibreLab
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

package com.github.mylibrelab.undo;

import java.util.Objects;

import VisualLogic.Basis;
import VisualLogic.VMObject;

/**
 * Incremental {@link EditCommand} recording a canvas resize on a circuit or front panel.
 */
public final class CanvasResizeCommand implements EditCommand {

    private final Basis basis;
    private final boolean frontPanel;
    private final int oldWidth;
    private final int oldHeight;
    private final int newWidth;
    private final int newHeight;

    public CanvasResizeCommand(final VMObject vm, final int oldWidth, final int oldHeight, final int newWidth,
            final int newHeight) {
        this.basis = Objects.requireNonNull(vm.owner, "vm.owner");
        this.frontPanel = vm == vm.owner.getFrontBasis();
        this.oldWidth = oldWidth;
        this.oldHeight = oldHeight;
        this.newWidth = newWidth;
        this.newHeight = newHeight;
    }

    @Override
    public void undo() {
        apply(oldWidth, oldHeight);
    }

    @Override
    public void redo() {
        apply(newWidth, newHeight);
    }

    @Override
    public String getDescription() {
        return "Resize canvas";
    }

    private void apply(final int width, final int height) {
        VMObject vm = frontPanel ? basis.getFrontBasis() : basis.getCircuitBasis();
        if (vm == null) {
            return;
        }
        vm.setSize(width, height);
        vm.reorderWireFrames();
        vm.processPropertyEditor();
        vm.repaint();
    }
}
