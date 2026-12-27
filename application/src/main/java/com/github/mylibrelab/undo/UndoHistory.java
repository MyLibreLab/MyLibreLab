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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import org.tinylog.Logger;

/**
 * Bounded hybrid undo/redo history supporting both O(1) incremental {@link EditCommand} entries and
 * full-file snapshot entries.
 *
 * <p>
 * High-frequency layout edits (element moves, resizes, canvas resizes, keyboard nudges) are stored
 * as {@link EditCommand}s and undo/redo in place without touching disk. Structural edits that still
 * use snapshots store a temporary snapshot file; stepping backward across a snapshot boundary
 * reloads the nearest earlier snapshot and replays any intermediate commands.
 *
 * <p>
 * Truncated redo branches, evicted old snapshots, and {@link #clear()} delete their temporary files
 * immediately so temporary storage does not leak.
 */
public final class UndoHistory {

    public static final int DEFAULT_MAX_ENTRIES = 100;

    private final Consumer<Path> snapshotLoader;
    private final int maxEntries;
    private final List<Entry> entries = new ArrayList<>();
    private int cursor = -1;

    private interface Entry {
    }

    private static final class BaselineEntry implements Entry {
    }

    private static final class SnapshotEntry implements Entry {
        final Path file;

        SnapshotEntry(final Path file) {
            this.file = Objects.requireNonNull(file, "snapshot file");
        }
    }

    private static final class CommandEntry implements Entry {
        final EditCommand command;

        CommandEntry(final EditCommand command) {
            this.command = Objects.requireNonNull(command, "command");
        }
    }

    public UndoHistory(final Consumer<Path> snapshotLoader) {
        this(snapshotLoader, DEFAULT_MAX_ENTRIES);
    }

    public UndoHistory(final Consumer<Path> snapshotLoader, final int maxEntries) {
        this.snapshotLoader = Objects.requireNonNull(snapshotLoader, "snapshotLoader");
        if (maxEntries < 2) {
            throw new IllegalArgumentException("maxEntries must be at least 2");
        }
        this.maxEntries = maxEntries;
    }

    /**
     * Resets the history with an initial snapshot baseline (cursor = 0, pointer = 1).
     */
    public void resetToSnapshot(final Path snapshotFile) {
        clear();
        entries.add(new SnapshotEntry(snapshotFile));
        cursor = 0;
    }

    /**
     * Resets the history with an in-memory baseline requiring no snapshot file (for pure command
     * histories or tests).
     */
    public void resetToBaseline() {
        clear();
        entries.add(new BaselineEntry());
        cursor = 0;
    }

    /**
     * Records an incremental edit applied on top of the current state.
     */
    public void recordCommand(final EditCommand command) {
        Objects.requireNonNull(command, "command");
        if (entries.isEmpty()) {
            entries.add(new BaselineEntry());
            cursor = 0;
        }
        truncateRedoTail();
        entries.add(new CommandEntry(command));
        cursor++;
        enforceCapacity();
    }

    /**
     * Records a full snapshot captured after a structural edit.
     */
    public void recordSnapshot(final Path snapshotFile) {
        Objects.requireNonNull(snapshotFile, "snapshotFile");
        truncateRedoTail();
        entries.add(new SnapshotEntry(snapshotFile));
        cursor++;
        enforceCapacity();
    }

    public boolean canUndo() {
        return cursor > 0;
    }

    public boolean canRedo() {
        return cursor >= 0 && cursor < entries.size() - 1;
    }

    /**
     * 1-based pointer matching legacy {@code Basis#getUndoPointer()} semantics ({@code > 1} when
     * undo is available).
     */
    public int getPointer() {
        return cursor + 1;
    }

    public int size() {
        return entries.size();
    }

    /**
     * Undoes one step.
     *
     * @return {@code true} if the state changed.
     */
    public boolean undo() {
        if (!canUndo()) {
            return false;
        }
        Entry leaving = entries.get(cursor);
        cursor--;
        if (leaving instanceof CommandEntry) {
            ((CommandEntry) leaving).command.undo();
            return true;
        }
        restoreStateAt(cursor);
        return true;
    }

    /**
     * Redoes one step.
     *
     * @return {@code true} if the state changed.
     */
    public boolean redo() {
        if (!canRedo()) {
            return false;
        }
        cursor++;
        Entry target = entries.get(cursor);
        if (target instanceof CommandEntry) {
            ((CommandEntry) target).command.redo();
            return true;
        }
        if (target instanceof SnapshotEntry) {
            snapshotLoader.accept(((SnapshotEntry) target).file);
            return true;
        }
        return false;
    }

    /**
     * Deletes all owned temporary snapshot files and empties the history.
     */
    public void clear() {
        for (Entry entry : entries) {
            deleteIfSnapshot(entry);
        }
        entries.clear();
        cursor = -1;
    }

    /** Returns the number of live temporary snapshot files currently held in history. */
    public int getSnapshotFileCount() {
        int count = 0;
        for (Entry entry : entries) {
            if (entry instanceof SnapshotEntry) {
                count++;
            }
        }
        return count;
    }

    private void restoreStateAt(final int targetIndex) {
        int baseSnapshot = -1;
        for (int i = targetIndex; i >= 0; i--) {
            if (entries.get(i) instanceof SnapshotEntry) {
                baseSnapshot = i;
                break;
            }
        }
        if (baseSnapshot < 0) {
            throw new IllegalStateException("Cannot restore across snapshot without an earlier snapshot baseline");
        }
        snapshotLoader.accept(((SnapshotEntry) entries.get(baseSnapshot)).file);
        for (int i = baseSnapshot + 1; i <= targetIndex; i++) {
            Entry step = entries.get(i);
            if (step instanceof CommandEntry) {
                ((CommandEntry) step).command.redo();
            }
        }
    }

    private void truncateRedoTail() {
        while (entries.size() - 1 > cursor) {
            Entry removed = entries.remove(entries.size() - 1);
            deleteIfSnapshot(removed);
        }
    }

    private void enforceCapacity() {
        while (entries.size() > maxEntries) {
            int nextSnapshot = findNextSnapshotAfter(0);
            if (nextSnapshot > 0 && nextSnapshot <= cursor) {
                // Evict the oldest snapshot and any commands between it and the next snapshot so index 0
                // stays a valid snapshot baseline.
                List<Entry> evicted = entries.subList(0, nextSnapshot);
                evicted.forEach(UndoHistory::deleteIfSnapshot);
                evicted.clear();
                cursor -= nextSnapshot;
            } else if (entries.get(0) instanceof BaselineEntry && entries.size() > 1 && cursor > 0) {
                // Pure command history (no snapshot baseline to replay from): drop oldest command.
                entries.remove(1);
                cursor--;
            } else {
                // Index 0 is a SnapshotEntry with no later snapshot yet; keep intermediate commands intact
                // so a future snapshot can still reconstruct every prior state faithfully.
                break;
            }
        }
    }

    private int findNextSnapshotAfter(final int start) {
        for (int i = start + 1; i < entries.size(); i++) {
            if (entries.get(i) instanceof SnapshotEntry) {
                return i;
            }
        }
        return -1;
    }

    private static void deleteIfSnapshot(final Entry entry) {
        if (entry instanceof SnapshotEntry) {
            try {
                Files.deleteIfExists(((SnapshotEntry) entry).file);
            } catch (IOException ex) {
                Logger.warn(ex, "Could not delete undo snapshot {}", ((SnapshotEntry) entry).file);
            }
        }
    }
}
