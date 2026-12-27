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

package com.github.mylibrelab.ui.ux;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import com.github.mylibrelab.model.DiagramDocument;
import com.github.mylibrelab.model.DiagramJsonCodec;

/**
 * Atomic auto-save and crash-recovery manager storing periodic {@code .autosave.vlogic.json}
 * snapshots of open diagrams so unsaved work is never lost.
 */
public final class AutoSaveManager {

    private static final String SUFFIX = ".autosave.vlogic.json";

    private final Path recoveryDir;

    public AutoSaveManager() {
        this(Path.of(System.getProperty("user.home"), "VisualLogic", "autosave"));
    }

    public AutoSaveManager(final Path recoveryDir) {
        this.recoveryDir = recoveryDir;
    }

    public Path getRecoveryDir() {
        return recoveryDir;
    }

    /**
     * Atomically writes a Git-diffable JSON recovery snapshot for {@code diagramKey}.
     */
    public Path saveSnapshot(final String diagramKey, final DiagramDocument doc) throws IOException {
        Files.createDirectories(recoveryDir);
        String safeKey = sanitizeKey(diagramKey);
        Path target = recoveryDir.resolve(safeKey + SUFFIX);
        Path tmp = Files.createTempFile(recoveryDir, safeKey + "-", ".tmp");
        try {
            Files.writeString(tmp, DiagramJsonCodec.toJson(doc), StandardCharsets.UTF_8);
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            return target;
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    public DiagramDocument loadSnapshot(final Path snapshotPath) throws IOException {
        return DiagramJsonCodec.read(snapshotPath);
    }

    public boolean clearSnapshot(final String diagramKey) throws IOException {
        Path target = recoveryDir.resolve(sanitizeKey(diagramKey) + SUFFIX);
        return Files.deleteIfExists(target);
    }

    public List<Path> listRecoverableSnapshots() throws IOException {
        if (!Files.isDirectory(recoveryDir)) {
            return List.of();
        }
        List<Path> found = new ArrayList<>();
        try (Stream<Path> stream = Files.list(recoveryDir)) {
            stream.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(SUFFIX))
                    .forEach(found::add);
        }
        found.sort(Comparator.comparingLong(AutoSaveManager::lastModifiedSafe).reversed());
        return found;
    }

    public int pruneOldSnapshots(final int maxToKeep) throws IOException {
        List<Path> snapshots = listRecoverableSnapshots();
        int deleted = 0;
        for (int i = Math.max(0, maxToKeep); i < snapshots.size(); i++) {
            if (Files.deleteIfExists(snapshots.get(i))) {
                deleted++;
            }
        }
        return deleted;
    }

    private static long lastModifiedSafe(final Path p) {
        try {
            return Files.getLastModifiedTime(p).toMillis();
        } catch (IOException ex) {
            return 0L;
        }
    }

    private static String sanitizeKey(final String key) {
        if (key == null || key.isBlank()) {
            return "untitled";
        }
        return key.replaceAll("[^A-Za-z0-9._-]", "_");
    }
}
