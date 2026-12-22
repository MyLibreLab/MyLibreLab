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

import com.github.mylibrelab.action.ActionContext;
import com.github.mylibrelab.action.BasicAction;
import com.github.mylibrelab.text.Text;

import VisualLogic.FrameMain;

/**
 * An action which is performed by the legacy main frame. It is disabled as long as the frame does
 * not exist.
 */
public abstract class LegacyAction extends BasicAction {

    protected LegacyAction(@NotNull final Text displayName) {
        this(displayName, null, null);
    }

    protected LegacyAction(@NotNull final Text displayName, @Nullable final Icon icon,
            @Nullable final Icon disabledIcon) {
        super(displayName, icon, disabledIcon);
    }

    /**
     * Performs the action.
     *
     * @param frame the legacy main frame.
     */
    protected abstract void perform(@NotNull final FrameMain frame);

    /**
     * Checks whether the action can be performed at the moment.
     *
     * @param frame the legacy main frame.
     * @return true if it can be performed.
     */
    protected boolean isAvailable(@NotNull final FrameMain frame) {
        return true;
    }

    @Override
    public final void actionPerformed(@NotNull final ActionContext context) {
        FrameMain frame = FrameMain.frm;
        if (frame != null && isAvailable(frame)) {
            perform(frame);
        }
    }

    @Override
    protected final void doUpdate(@NotNull final ActionContext context) {
        FrameMain frame = FrameMain.frm;
        getPresentation().setEnabled(frame != null && isAvailable(frame));
    }
}
