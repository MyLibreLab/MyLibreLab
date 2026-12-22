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

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import org.junit.jupiter.api.Test;

import com.github.mylibrelab.action.ActionContext;
import com.github.mylibrelab.action.AnAction;
import com.github.mylibrelab.action.AnActionGroup;
import com.github.mylibrelab.service.ServiceManager;

import VisualLogic.FrameMain;

class LegacyActionTest {

    private static List<AnAction> legacyActions() {
        return StreamSupport.stream(ServiceManager.getAllServices(AnAction.class).spliterator(), false)
                .filter(a -> a.getClass().getName().contains(".legacybridge.actions."))
                .filter(a -> !(a instanceof AnActionGroup)).collect(Collectors.toList());
    }

    @Test
    void allLegacyMenuEntriesAreRegistered() {
        List<String> names = legacyActions().stream().map(a -> a.getClass().getSimpleName()).sorted()
                .collect(Collectors.toList());
        assertEquals(39, names.size(), names::toString);
    }

    @Test
    void actionsAreDisabledAndHarmlessWithoutFrame() {
        assertNull(FrameMain.frm);
        ActionContext context = new ActionContext();
        for (AnAction action : legacyActions()) {
            if (!(action instanceof LegacyAction)) continue;
            action.update(context);
            assertFalse(action.canBePerformed(), action::getIdentifier);
            assertDoesNotThrow(() -> action.actionPerformed(context), action::getIdentifier);
        }
    }

    @Test
    void onlyTheSettingsDoNotNeedTheLegacyFrame() {
        List<String> others = legacyActions().stream().filter(a -> !(a instanceof LegacyAction))
                .map(a -> a.getClass().getSimpleName()).collect(Collectors.toList());
        assertEquals(List.of("ShowSettingsAction"), others);
    }
}
