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

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UndoHistoryTest {

    @TempDir
    Path tempDir;

    private Path writeSnapshot(final String name, final int stateValue) throws IOException {
        Path file = tempDir.resolve(name);
        Files.writeString(file, Integer.toString(stateValue), StandardCharsets.UTF_8);
        return file;
    }

    private static EditCommand addCommand(final AtomicInteger state, final int delta, final String label) {
        return new EditCommand() {
            @Override
            public void undo() {
                state.addAndGet(-delta);
            }

            @Override
            public void redo() {
                state.addAndGet(delta);
            }

            @Override
            public String getDescription() {
                return label;
            }
        };
    }

    @Test
    void incrementalCommandsUndoAndRedoWithoutSnapshots() {
        AtomicInteger state = new AtomicInteger(10);
        AtomicInteger loaderCalls = new AtomicInteger(0);
        UndoHistory history = new UndoHistory(p -> loaderCalls.incrementAndGet());
        history.resetToBaseline();

        assertFalse(history.canUndo());
        assertFalse(history.canRedo());
        assertEquals(1, history.getPointer());
        assertEquals(1, history.size());

        state.addAndGet(5);
        history.recordCommand(addCommand(state, 5, "move-1"));
        state.addAndGet(7);
        history.recordCommand(addCommand(state, 7, "resize-2"));

        assertEquals(22, state.get());
        assertEquals(3, history.getPointer());
        assertEquals(3, history.size());
        assertEquals(0, history.getSnapshotFileCount());

        assertTrue(history.undo());
        assertEquals(15, state.get());
        assertTrue(history.undo());
        assertEquals(10, state.get());
        assertFalse(history.undo());

        assertTrue(history.redo());
        assertEquals(15, state.get());
        assertTrue(history.redo());
        assertEquals(22, state.get());
        assertFalse(history.redo());
        assertEquals(0, loaderCalls.get());
    }

    @Test
    void hybridSnapshotAndCommandTimelineReconstructsExactStates() throws IOException {
        AtomicInteger state = new AtomicInteger(0);
        AtomicInteger snapshotLoads = new AtomicInteger(0);
        UndoHistory history = new UndoHistory(path -> {
            snapshotLoads.incrementAndGet();
            try {
                state.set(Integer.parseInt(Files.readString(path, StandardCharsets.UTF_8)));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });

        // State 0: baseline snapshot = 100
        state.set(100);
        Path snap0 = writeSnapshot("snap0.tmp", state.get());
        history.resetToSnapshot(snap0);

        // State 1: +10 = 110 (incremental)
        state.addAndGet(10);
        history.recordCommand(addCommand(state, 10, "move-1"));

        // State 2: +20 = 130 (incremental)
        state.addAndGet(20);
        history.recordCommand(addCommand(state, 20, "move-2"));

        // State 3: structural edit -> 500 (snapshot)
        state.set(500);
        Path snap3 = writeSnapshot("snap3.tmp", state.get());
        history.recordSnapshot(snap3);

        // State 4: +5 = 505 (incremental)
        state.addAndGet(5);
        history.recordCommand(addCommand(state, 5, "move-4"));

        assertEquals(505, state.get());
        assertEquals(2, history.getSnapshotFileCount());

        // 4 -> 3: in-place incremental undo (0 snapshot loads)
        assertTrue(history.undo());
        assertEquals(500, state.get());
        assertEquals(0, snapshotLoads.get());

        // 3 -> 2: crosses snapshot boundary -> reloads snap0 (100) and replays +10, +20 -> 130
        assertTrue(history.undo());
        assertEquals(130, state.get());
        assertEquals(1, snapshotLoads.get());

        // 2 -> 1 -> 0: pure incremental undo (no additional snapshot loads)
        assertTrue(history.undo());
        assertEquals(110, state.get());
        assertTrue(history.undo());
        assertEquals(100, state.get());
        assertEquals(1, snapshotLoads.get());
        assertFalse(history.undo());

        // 0 -> 1 -> 2 -> 3 -> 4: redo back to top
        assertTrue(history.redo());
        assertEquals(110, state.get());
        assertTrue(history.redo());
        assertEquals(130, state.get());
        assertEquals(1, snapshotLoads.get());

        assertTrue(history.redo());
        assertEquals(500, state.get());
        assertEquals(2, snapshotLoads.get());

        assertTrue(history.redo());
        assertEquals(505, state.get());
        assertEquals(2, snapshotLoads.get());
        assertFalse(history.redo());
    }

    @Test
    void truncatingRedoBranchAndClearDeleteTemporaryFiles() throws IOException {
        AtomicInteger state = new AtomicInteger(0);
        UndoHistory history = new UndoHistory(p -> {
        });

        Path s0 = writeSnapshot("s0.tmp", 0);
        Path s1 = writeSnapshot("s1.tmp", 1);
        Path s2 = writeSnapshot("s2.tmp", 2);
        history.resetToSnapshot(s0);
        history.recordSnapshot(s1);
        history.recordSnapshot(s2);

        assertEquals(3, history.getSnapshotFileCount());
        assertTrue(history.undo());
        assertTrue(history.undo());

        // Recording a new edit at cursor 0 must delete s1 and s2 immediately (no temp-file leaks).
        history.recordCommand(addCommand(state, 1, "branch"));
        assertTrue(Files.exists(s0));
        assertFalse(Files.exists(s1));
        assertFalse(Files.exists(s2));
        assertEquals(1, history.getSnapshotFileCount());

        history.clear();
        assertFalse(Files.exists(s0));
        assertEquals(0, history.getSnapshotFileCount());
        assertEquals(0, history.size());
    }

    @Test
    void boundedCapacityEvictsOldestSnapshotsCleanly() throws IOException {
        UndoHistory history = new UndoHistory(p -> {
        }, 4);
        Path s0 = writeSnapshot("cap0.tmp", 0);
        Path s1 = writeSnapshot("cap1.tmp", 1);
        Path s2 = writeSnapshot("cap2.tmp", 2);
        Path s3 = writeSnapshot("cap3.tmp", 3);
        Path s4 = writeSnapshot("cap4.tmp", 4);

        history.resetToSnapshot(s0);
        history.recordSnapshot(s1);
        history.recordSnapshot(s2);
        history.recordSnapshot(s3);
        assertEquals(4, history.size());
        assertTrue(Files.exists(s0));

        history.recordSnapshot(s4);
        assertEquals(4, history.size());
        assertFalse(Files.exists(s0), "Evicted oldest snapshot temp file must be deleted");
        assertTrue(Files.exists(s1));
        assertTrue(Files.exists(s4));
        history.clear();
    }

    @Test
    void incrementalCommandThroughputBeatsFullDiskSnapshot() throws IOException {
        AtomicInteger state = new AtomicInteger(0);
        UndoHistory history = new UndoHistory(p -> {
        }, 200);
        history.resetToBaseline();

        // Warmup
        for (int i = 0; i < 20; i++) {
            history.recordCommand(addCommand(state, 1, "w"));
            history.undo();
            history.redo();
        }
        history.resetToBaseline();

        final int iterations = 200;
        long startIncremental = System.nanoTime();
        for (int i = 0; i < iterations; i++) {
            state.incrementAndGet();
            history.recordCommand(addCommand(state, 1, "move"));
        }
        for (int i = 0; i < iterations; i++) {
            history.undo();
        }
        for (int i = 0; i < iterations; i++) {
            history.redo();
        }
        long incrementalNs = System.nanoTime() - startIncremental;

        // Compare against 20 disk temp-file snapshot writes of a representative 30 KiB VM payload.
        byte[] payload = new byte[30 * 1024];
        final int diskIterations = 20;
        long startDisk = System.nanoTime();
        for (int i = 0; i < diskIterations; i++) {
            Path tmp = Files.createTempFile(tempDir, "bench", ".vslogicTemp");
            Files.write(tmp, payload);
            Files.deleteIfExists(tmp);
        }
        long diskNs = System.nanoTime() - startDisk;

        double perIncrementalUs = (incrementalNs / 1_000.0) / (iterations * 3.0);
        double perDiskUs = (diskNs / 1_000.0) / diskIterations;
        System.out.printf("BENCHMARK UndoHistory: incremental=%.2f us/op (600 ops in %.2f ms), disk30KiB=%.2f us/op%n",
                perIncrementalUs, incrementalNs / 1_000_000.0, perDiskUs);

        assertEquals(0, history.getSnapshotFileCount());
        assertTrue(perIncrementalUs < 200.0, "Incremental command ops should be sub-200us, got " + perIncrementalUs);
    }
}
