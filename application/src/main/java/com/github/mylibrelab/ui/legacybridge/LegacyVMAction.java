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

package com.github.mylibrelab.ui.legacybridge;

import javax.swing.*;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import com.github.mylibrelab.text.Text;

import VisualLogic.Basis;
import VisualLogic.FrameMain;

/**
 * An action for the VM which is currently selected in the legacy main frame. It is disabled if no
 * VM is open.
 */
public abstract class LegacyVMAction extends LegacyAction {

    protected LegacyVMAction(@NotNull final Text displayName) {
        super(displayName);
    }

    protected LegacyVMAction(@NotNull final Text displayName, @Nullable final Icon icon,
            @Nullable final Icon disabledIcon) {
        super(displayName, icon, disabledIcon);
    }

    /**
     * Performs the action.
     *
     * @param frame the legacy main frame.
     * @param vm the selected VM.
     */
    protected abstract void perform(@NotNull final FrameMain frame, @NotNull final Basis vm);

    /**
     * Checks whether the action can be performed at the moment.
     *
     * @param vm the selected VM.
     * @return true if it can be performed.
     */
    protected boolean isAvailable(@NotNull final Basis vm) {
        return true;
    }

    @Override
    protected final void perform(@NotNull final FrameMain frame) {
        Basis vm = frame.getActualBasis();
        if (vm != null) perform(frame, vm);
    }

    @Override
    protected final boolean isAvailable(@NotNull final FrameMain frame) {
        Basis vm = frame.getActualBasis();
        return vm != null && isAvailable(vm);
    }
}
