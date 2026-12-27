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

import java.util.Objects;

import VisualLogic.Draht;
import VisualLogic.VMObject;

/**
 * Stable immutable identifier for a wire inside a circuit or Sub-VM.
 */
public record WireKey(int scopeId, int sourceElementId, int sourcePin, int destElementId, int destPin) {

    public static WireKey ofRoot(final int sourceElementId, final int sourcePin,
            final int destElementId, final int destPin) {
        return new WireKey(0, sourceElementId, sourcePin, destElementId, destPin);
    }

    public static WireKey of(final Draht draht) {
        Objects.requireNonNull(draht, "draht");
        return new WireKey(scopeOf(draht.getVMObject()),
                draht.sourceElementID, draht.sourcePin,
                draht.destElementID, draht.destPin);
    }

    /**
     * Computes a scope identifier distinguishing Sub-VM diagrams from the root circuit.
     */
    public static int scopeOf(final VMObject vm) {
        if (vm == null || vm.owner == null || vm.owner.ownerBasis == null) {
            return 0;
        }
        return System.identityHashCode(vm);
    }

    @Override
    public String toString() {
        String prefix = scopeId == 0 ? "" : "sub#" + scopeId + ":";
        return prefix + "E" + sourceElementId + ":" + sourcePin + "->E" + destElementId + ":" + destPin;
    }
}
