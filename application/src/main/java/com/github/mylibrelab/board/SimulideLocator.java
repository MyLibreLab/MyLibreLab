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

package com.github.mylibrelab.board;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jetbrains.annotations.Nullable;
import org.tinylog.Logger;

/**
 * Finds the installation of SimulIDE and the parts for its circuits.
 */
final class SimulideLocator {

    /** The name of the environment variable with the folder or program of SimulIDE. */
    static final String HOME = "SIMULIDE_HOME";
    /**
     * Only programs with this function can be connected without a serial port. It came with version 2.
     */
    private static final byte[] MARKER = "sendMsgToHost".getBytes(StandardCharsets.US_ASCII);
    private static final String UNREADABLE = "{} can't be read";
    private static final Pattern VERSION = Pattern.compile("simulide[_ -]?v?(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final String NAME = "simulide";
    private static final String APP_IMAGE = ".appimage";
    private static final int DEPTH = 3;
    private static final boolean WINDOWS = File.separatorChar == '\\';
    /** Whether the programs seen so far can be used. Their files are large. */
    private static final Map<String, Boolean> USABLE = new ConcurrentHashMap<>();

    /**
     * How SimulIDE is started.
     */
    static final class Installation {
        final File program;
        /** The working directory. SimulIDE also searches for parts in its folder "data". */
        final File directory;

        Installation(final File program, final File directory) {
            this.program = program;
            this.directory = directory;
        }
    }

    private final Map<String, String> environment = new LinkedHashMap<>();
    private final List<File> bases;
    private final List<File> places;
    private final Set<File> old = new LinkedHashSet<>();

    /**
     * Creates a locator.
     *
     * @param environment the environment variables.
     * @param bases folders of MyLibreLab. A folder whose name starts with SimulIDE next to one of them
     *        or
     *        their parents is found.
     */
    SimulideLocator(final Map<String, String> environment, final List<File> bases) {
        this(environment, bases, usualPlaces(environment));
    }

    SimulideLocator(final Map<String, String> environment, final List<File> bases, final List<File> places) {
        environment.forEach((name, value) -> this.environment.put(name.toUpperCase(Locale.ROOT), value));
        this.bases = bases;
        this.places = places;
    }

    private static List<File> usualPlaces(final Map<String, String> environment) {
        List<File> result = new ArrayList<>();
        String home = System.getProperty("user.home", "");
        for (String name : new String[] {"C:/tools", environment.getOrDefault("ProgramFiles", ""),
                environment.getOrDefault("LOCALAPPDATA", ""), "/opt", "/usr/local", "/usr/local/bin", home,
                home + "/Applications", home + "/.local/bin"}) {
            if (!name.isEmpty()) {
                result.add(new File(name));
            }
        }
        return result;
    }

    /**
     * Searches for SimulIDE.
     *
     * @param setting a folder or program chosen by the user, or an empty string.
     * @param types the parts of the circuit which don't belong to the program, such as Uno.
     * @return the installation.
     * @throws BoardException if there is none which can be used. The message says what is missing.
     */
    Installation find(final String setting, final Set<String> types) throws BoardException {
        List<File> found = programs(setting);
        File program = found.stream().filter(this::isUsable).findFirst().orElse(null);
        if (program != null) {
            return new Installation(program, partsFolder(program, types));
        }
        if (!old.isEmpty()) {
            throw new BoardException(BoardException.SIMULATOR, "The SimulIDE in " + old.iterator().next()
                    + " is too old. This connection needs version 2 or newer from https://simulide.com. "
                    + "Version 1.1 can only be used with a virtual serial port, see docs/boards.md.");
        }
        throw new BoardException(BoardException.SIMULATOR,
                "SimulIDE was not found. Get version 2 or newer from https://simulide.com and unpack it to a folder "
                        + "SimulIDE next to MyLibreLab, or set " + HOME
                        + " or the property \"Simulator\" of the element to its folder or program.");
    }

    private List<File> programs(final String setting) throws BoardException {
        if (!setting.isBlank()) {
            return chosen(setting.trim(), "the element");
        }
        String home = environment.getOrDefault(HOME, "");
        if (!home.isBlank()) {
            return chosen(home.trim(), HOME);
        }
        Set<File> found = new LinkedHashSet<>();
        for (File base : bases) {
            for (File folder = base.getAbsoluteFile(); folder != null; folder = folder.getParentFile()) {
                searchFolders(folder, found);
            }
        }
        for (String entry : environment.getOrDefault("PATH", "").split(Pattern.quote(File.pathSeparator))) {
            if (!entry.isBlank()) {
                search(new File(entry), 1, found);
            }
        }
        for (File place : places) {
            search(place, 1, found);
            searchFolders(place, found);
        }
        return new ArrayList<>(found);
    }

    private static List<File> chosen(final String location, final String origin) throws BoardException {
        File file = new File(location).getAbsoluteFile();
        Set<File> found = new LinkedHashSet<>();
        if (file.isFile()) {
            found.add(file);
        } else {
            search(file, DEPTH, found);
        }
        if (found.isEmpty()) {
            throw new BoardException(BoardException.SIMULATOR,
                    "There is no SimulIDE in " + location + " (from " + origin + ").");
        }
        return new ArrayList<>(found);
    }

    /** Searches in the folders whose name starts with SimulIDE, the newest version first. */
    private static void searchFolders(final File folder, final Set<File> found) {
        File[] children =
                folder.listFiles(
                        file -> file.getName().toLowerCase(Locale.ROOT).startsWith(NAME) && file.isDirectory());
        if (children != null) {
            Set<File> programs = new LinkedHashSet<>();
            for (File child : children) {
                search(child, DEPTH, programs);
            }
            programs.stream().sorted(Comparator.comparing(program -> -version(program.getParentFile())))
                    .forEach(found::add);
        }
    }

    private static void search(final File folder, final int depth, final Set<File> found) {
        File[] children = folder.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            if (isProgram(child)) {
                found.add(child.getAbsoluteFile());
            }
        }
        if (depth > 1) {
            for (File child : children) {
                if (child.isDirectory()) {
                    search(child, depth - 1, found);
                }
            }
        }
    }

    private static boolean isProgram(final File file) {
        String name = file.getName().toLowerCase(Locale.ROOT);
        return (name.equals(NAME) && !WINDOWS || name.equals(NAME + ".exe")
                || name.startsWith(NAME) && name.endsWith(APP_IMAGE))
                && file.isFile() && file.canExecute();
    }

    private static int version(final File file) {
        Matcher matcher = VERSION.matcher(file.getName());
        return matcher.find() ? Integer.parseInt(matcher.group(1)) : 0;
    }

    private static boolean isNew(final File program) {
        try {
            return contains(program, MARKER);
        } catch (IOException e) {
            Logger.debug(e, UNREADABLE, program);
            return false;
        }
    }

    private boolean isUsable(final File program) {
        boolean usable;
        if (isAppImage(program)) {
            // An AppImage is compressed, so only the names tell the version.
            int version = version(program);
            for (File folder = program.getParentFile(); version == 0 && folder != null; folder =
                    folder.getParentFile()) {
                version = version(folder);
            }
            usable = version == 0 || version >= 2;
        } else {
            usable = USABLE.computeIfAbsent(program + "|" + program.length() + "|" + program.lastModified(),
                    key -> isNew(program));
        }
        if (!usable) {
            old.add(program);
        }
        return usable;
    }

    /** The official program for Linux is an AppImage whose name is only "simulide". */
    private static boolean isAppImage(final File program) {
        if (program.getName().toLowerCase(Locale.ROOT).endsWith(APP_IMAGE)) {
            return true;
        }
        try (InputStream stream = new java.io.FileInputStream(program)) {
            byte[] start = stream.readNBytes(11);
            return start.length == 11 && start[8] == 'A' && start[9] == 'I' && start[10] == 2;
        } catch (IOException e) {
            return false;
        }
    }

    private static boolean contains(final File file, final byte[] text) throws IOException {
        byte[] block = new byte[1 << 20];
        try (InputStream stream = new java.io.FileInputStream(file)) {
            int kept = 0;
            for (int read = stream.read(block); read > 0; read = stream.read(block, kept, block.length - kept)) {
                int size = kept + read;
                for (int i = 0; i <= size - text.length; i++) {
                    if (block[i] == text[0] && Arrays.equals(block, i, i + text.length, text, 0, text.length)) {
                        return true;
                    }
                }
                // The text can lie across two blocks.
                kept = Math.min(size, text.length - 1);
                System.arraycopy(block, size - kept, block, 0, kept);
            }
            return false;
        }
    }

    /**
     * Returns the folder in which SimulIDE must be started to find the parts.
     *
     * <p>
     * Version 2 comes without the Arduino boards. They are installed with its own installer or taken
     * from an installation of version 1.1, whose parts can still be used.
     */
    private File partsFolder(final File program, final Set<String> types) throws BoardException {
        File directory = program.getParentFile();
        List<File> sets = new ArrayList<>();
        for (File settings : settingsFolders()) {
            sets.add(new File(settings, "data"));
            sets.add(new File(settings, "components"));
            File user = userFolder(new File(settings, "simulide.ini"));
            if (user != null) {
                sets.add(user);
                sets.add(new File(user, "components"));
            }
        }
        List<String> missing = new ArrayList<>();
        for (String type : types) {
            if (sets.stream().noneMatch(folder -> hasPart(folder, type))) {
                missing.add(type);
            }
        }
        if (missing.isEmpty()) {
            return directory;
        }
        Set<File> candidates = new LinkedHashSet<>(List.of(directory));
        for (File other : programs("")) {
            candidates.add(other.getParentFile());
        }
        for (File candidate : candidates) {
            if (missing.stream().allMatch(type -> hasPart(new File(candidate, "data"), type))) {
                return candidate;
            }
        }
        throw new BoardException(BoardException.SIMULATOR, "SimulIDE has no part " + String.join(", ", missing)
                + ". Start SimulIDE, open the second tab at its left side and install the sets Arduino and AVR.");
    }

    /**
     * Returns the folders where SimulIDE keeps its settings, depending on how it was installed.
     */
    List<File> settingsFolders() {
        List<File> result = new ArrayList<>();
        String roaming = environment.getOrDefault("APPDATA", "");
        if (!roaming.isEmpty()) {
            result.add(new File(roaming, NAME));
        }
        String data = environment.getOrDefault("XDG_DATA_HOME", "");
        if (data.isEmpty() && environment.containsKey("HOME")) {
            data = environment.get("HOME") + "/.local/share";
        }
        if (!data.isEmpty()) {
            result.add(new File(data, NAME));
            result.add(new File(data, "AppRun"));
        }
        return result;
    }

    @Nullable
    private static File userFolder(final File settings) {
        if (!settings.isFile()) {
            return null;
        }
        try {
            for (String line : Files.readAllLines(settings.toPath(), StandardCharsets.ISO_8859_1)) {
                if (line.startsWith("120userPath=")) {
                    return new File(line.substring(line.indexOf('=') + 1).trim());
                }
            }
        } catch (IOException e) {
            Logger.debug(e, UNREADABLE, settings);
        }
        return null;
    }

    /** A set of parts is a folder with a list of its parts. */
    private static boolean hasPart(final File folder, final String type) {
        List<File> folders = new ArrayList<>(List.of(folder));
        File[] children = folder.listFiles(File::isDirectory);
        if (children != null) {
            folders.addAll(Arrays.asList(children));
        }
        for (File set : folders) {
            File[] lists = set.listFiles((parent, name) -> name.endsWith(".xml"));
            for (File list : lists == null ? new File[0] : lists) {
                try {
                    if (Files.readString(list.toPath(), StandardCharsets.ISO_8859_1)
                            .contains("name=\"" + type + "\"")) {
                        return true;
                    }
                } catch (IOException e) {
                    Logger.debug(e, UNREADABLE, list);
                }
            }
        }
        return false;
    }
}
