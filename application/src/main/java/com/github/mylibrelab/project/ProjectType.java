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

package com.github.mylibrelab.project;

import org.jetbrains.annotations.NotNull;

/**
 * The kind of a {@link Project}. It decides which elements are offered and how a VM is started.
 */
public enum ProjectType {

    /**
     * The VMs are executed by the application.
     */
    STANDARD(""),
    /**
     * The VMs are translated to code for a programmable logic controller.
     */
    SPS("SPS");

    private final String id;

    ProjectType(final String id) {
        this.id = id;
    }

    /**
     * The value used in the project file.
     */
    @NotNull
    String getId() {
        return id;
    }

    @NotNull
    static ProjectType fromId(@NotNull final String id) {
        return SPS.id.equalsIgnoreCase(id) ? SPS : STANDARD;
    }
}
