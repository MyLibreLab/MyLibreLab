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

package com.github.mylibrelab.ui.icons;

import java.awt.*;

import javax.swing.*;

import org.jetbrains.annotations.NotNull;

import com.github.weisj.darklaf.icons.IconLoader;


/**
 * Container class for all available icons.
 */
public class AllIcons {

    private static final String STATIC_DATA_HOLDER = "Static data holder";

    private AllIcons() {
        throw new IllegalStateException(STATIC_DATA_HOLDER);
    }

    @NotNull
    public static Image asWindowIcon(@NotNull final Icon icon, final Window window) {
        return IconLoader.createFrameIcon(icon, window);
    }

    public static final @NotNull Icon LOGO = Icons.load("mylibrelab.svg");
    public static final @NotNull Icon THEME_SETTINGS = Icons.internal("menu/themeSettings.svg");
    public static final @NotNull Icon CONTEXT_HELP = Icons.load("contextHelp.svg");
    public static final @NotNull Icon CONTEXT_HELP_DISABLED = Icons.load("contextHelpDisabled.svg");

    public static final class Actions {
        private Actions() {
            throw new IllegalStateException(STATIC_DATA_HOLDER);
        }

        public static final @NotNull Icon Undo = Icons.internal("menu/undo.svg");
        public static final @NotNull Icon UndoDisabled = Icons.internal("menu/undoDisabled.svg");
        public static final @NotNull Icon Redo = Icons.internal("menu/redo.svg");
        public static final @NotNull Icon RedoDisabled = Icons.internal("menu/redoDisabled.svg");
        public static final @NotNull Icon Cut = Icons.internal("menu/cut.svg");
        public static final @NotNull Icon CutDisabled = Icons.internal("menu/cutDisabled.svg");
        public static final @NotNull Icon Copy = Icons.internal("menu/copy.svg");
        public static final @NotNull Icon CopyDisabled = Icons.internal("menu/copyDisabled.svg");
        public static final @NotNull Icon Paste = Icons.internal("menu/paste.svg");
        public static final @NotNull Icon PasteDisabled = Icons.internal("menu/pasteDisabled.svg");
        public static final @NotNull Icon Delete = Icons.internal("menu/delete.svg");
        public static final @NotNull Icon DeleteDisabled = Icons.internal("menu/deleteDisabled.svg");
        public static final @NotNull Icon Settings = Icons.internal("menu/settings.svg");
        public static final @NotNull Icon Revert = Icons.internal("misc/revert.svg");
        public static final @NotNull Icon RevertDisabled = Icons.internal("misc/revertDisabled.svg");
    }

    /**
     * Icons of the legacy frames.
     */
    public static final class Legacy {
        private Legacy() {
            throw new IllegalStateException(STATIC_DATA_HOLDER);
        }

        public static final @NotNull Icon NEW_DOCUMENT = Icons.load("new_document.svg", false);
        public static final @NotNull Icon OPEN = Icons.load("open.svg", false);
        public static final @NotNull Icon SAVE = Icons.internal("menu/save.svg");
        public static final @NotNull Icon UNDO = Icons.load("undo.svg", true);
        public static final @NotNull Icon REDO = Icons.load("redo.svg", true);
        public static final @NotNull Icon CUT = Icons.load("cut.svg", true);
        public static final @NotNull Icon COPY = Icons.load("copy.svg", true);
        public static final @NotNull Icon PASTE = Icons.load("paste.svg", true);
        public static final @NotNull Icon REFRESH = Icons.load("refresh.svg", true);
        public static final @NotNull Icon PREFERENCES = Icons.load("preferences.svg", true);
        public static final @NotNull Icon VARIABLES = Icons.load("variables.svg", true);
        public static final @NotNull Icon LEGEND = Icons.load("legend.svg", true);
        public static final @NotNull Icon PLAY = Icons.load("play.svg", false);
        public static final @NotNull Icon DEBUG = Icons.load("debug.svg", true);
        public static final @NotNull Icon STOP = Icons.load("stop.svg", false);
        public static final @NotNull Icon PAUSE = Icons.load("pause.svg", true);
        public static final @NotNull Icon RESUME = Icons.load("resume.svg", false);
        public static final @NotNull Icon STEP = Icons.load("step.svg", true);
        public static final @NotNull Icon GRAPH_NUMERIC = Icons.load("graph_numeric.svg", true);
        public static final @NotNull Icon GRAPH_DIGITAL = Icons.load("graph_digital.svg", true);
        public static final @NotNull Icon TESTPOINT = Icons.load("testpoint.svg", true);
        public static final @NotNull Icon TERMINAL = Icons.load("terminal.svg", true);
        public static final @NotNull Icon PACKAGE = Icons.load("package.svg", false);
        public static final @NotNull Icon INFORMATION = Icons.load("information.svg", true);
        public static final @NotNull Icon PRINT = Icons.load("print.svg", true);
        public static final @NotNull Icon EXPORT = Icons.load("export.svg", true);
        public static final @NotNull Icon EXIT = Icons.load("exit.svg", true);
        public static final @NotNull Icon LOCK = Icons.load("lock.svg", true);
        public static final @NotNull Icon UNLOCK = Icons.load("unlock.svg", true);
        public static final @NotNull Icon LANGUAGE = Icons.load("internet.svg", true);
        public static final @NotNull Icon ADD_ELEMENT = Icons.load("add_package.svg", false);
        public static final @NotNull Icon WATCH = Icons.internal("misc/eye.svg");
        public static final @NotNull Icon ERROR_LOG = Icons.load("error_log.svg", true);
        public static final @NotNull Icon HELP = Icons.load("help.svg", false);
        public static final @NotNull Icon INTERNET = Icons.load("internet.svg", true);
        public static final @NotNull Icon UPDATE = Icons.load("import.svg", true);
        public static final @NotNull Icon ARROW_LEFT = Icons.load("arrow_left.svg", true);
        public static final @NotNull Icon ARROW_RIGHT = Icons.load("arrow_right.svg", true);
        public static final @NotNull Icon COMPILE = Icons.load("hammer.svg", true);
        public static final @NotNull Icon SEARCH = Icons.internal("navigation/search.svg");
        public static final @NotNull Icon BACK = Icons.load("back.svg", true);
        public static final @NotNull Icon CLOSE_TAB = Icons.load("close_bold.svg", true);
        public static final @NotNull Icon VM = Icons.load("vm.svg");
        public static final @NotNull Icon SOURCE_FILE = Icons.internal("files/text.svg");
        public static final @NotNull Icon SHOW_NAMES = Icons.load("legend.svg");
        public static final @NotNull Icon PROJECT = Icons.load("package.svg", false);
        public static final @NotNull Icon FOLDER = Icons.internal("files/folder.svg");
        public static final @NotNull Icon EXECUTABLE = Icons.load("play.svg", false);
    }
}
