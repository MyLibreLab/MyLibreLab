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

package com.github.mylibrelab.distribution;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import com.github.mylibrelab.project.Project;
import com.github.mylibrelab.project.ProjectType;

/**
 * Self-contained standalone application packager replacing the broken legacy
 * {@code DistributionStarter.jar} exporter.
 *
 * <p>
 * Copies the entire project tree (including Sub-VM subdirectories and resources), writes the
 * executable marker and {@code project.myopenlab} manifest, optionally bundles the portable
 * MyLibreLab runtime when available, and generates cross-platform Windows ({@code start.bat}) and
 * Unix/macOS ({@code start.sh}) launchers that boot directly into Front Panel runtime mode.
 */
public final class StandalonePackager {

    private static final String RUNTIME_DIR_NAME = "runtime";
    private static final String LIB_DIR_NAME = "lib";
    private static final String ELEMENTS_DIR_NAME = "elements";

    private StandalonePackager() {}

    public record PackageResult(
            Path outputDir,
            int copiedFiles,
            Path windowsLauncher,
            Path unixLauncher,
            boolean bundledRuntime) {}

    /**
     * Packages a MyLibreLab project directory into a runnable standalone distribution directory.
     *
     * @param projectDir source project folder containing {@code mainVm}
     * @param outputDir destination folder for the standalone distribution
     * @param mainVm filename of the startup VM inside {@code projectDir}
     * @param myLibreLabHome optional MyLibreLab portable home containing {@code runtime/},
     *        {@code lib/}, and {@code elements/}
     * @param bundleRuntime if {@code true} and {@code myLibreLabHome} contains {@code runtime/}
     *        and {@code lib/}, embeds them inside {@code outputDir} for zero-install execution
     */
    public static PackageResult build(final Path projectDir, final Path outputDir, final String mainVm,
            final Path myLibreLabHome, final boolean bundleRuntime) throws IOException {
        if (!Files.isDirectory(projectDir)) {
            throw new IOException("Project directory does not exist: " + projectDir);
        }
        if (mainVm == null || mainVm.isBlank()) {
            throw new IOException("Main VM filename must be specified");
        }
        Path mainVmPath = projectDir.resolve(mainVm);
        if (!Files.isRegularFile(mainVmPath)) {
            throw new IOException("Main VM not found: " + mainVmPath);
        }

        Files.createDirectories(outputDir);
        Path appProjectDir = outputDir.resolve("project");
        int copied = copyDirectory(projectDir, appProjectDir);

        Files.writeString(appProjectDir.resolve(Project.EXECUTABLE_FILE_NAME), "", StandardCharsets.UTF_8);
        Project.load(appProjectDir).withMainVm(mainVm).withType(ProjectType.STANDARD).save();

        boolean embedded = false;
        if (bundleRuntime && hasPortableRuntime(myLibreLabHome)) {
            copyDirectory(myLibreLabHome.resolve(RUNTIME_DIR_NAME), outputDir.resolve(RUNTIME_DIR_NAME));
            copyDirectory(myLibreLabHome.resolve(LIB_DIR_NAME), outputDir.resolve(LIB_DIR_NAME));
            if (Files.isDirectory(myLibreLabHome.resolve(ELEMENTS_DIR_NAME))) {
                copyDirectory(myLibreLabHome.resolve(ELEMENTS_DIR_NAME), outputDir.resolve(ELEMENTS_DIR_NAME));
            }
            embedded = true;
        }

        String fallbackElements = myLibreLabHome != null
                ? myLibreLabHome.resolve(ELEMENTS_DIR_NAME).toAbsolutePath().toString()
                : "./elements";
        Path winLauncher = writeWindowsLauncher(outputDir, embedded, fallbackElements);
        Path unixLauncher = writeUnixLauncher(outputDir, embedded, fallbackElements);

        return new PackageResult(outputDir, copied, winLauncher, unixLauncher, embedded);
    }

    /**
     * Archives a built standalone distribution directory into a single portable {@code .zip}.
     */
    public static void packToZip(final Path distributionDir, final Path zipFile) throws IOException {
        Path parent = zipFile.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(zipFile))) {
            Files.walkFileTree(distributionDir, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(final Path file, final BasicFileAttributes attrs)
                        throws IOException {
                    String entryName = distributionDir.relativize(file).toString().replace('\\', '/');
                    zos.putNextEntry(new ZipEntry(entryName));
                    Files.copy(file, zos);
                    zos.closeEntry();
                    return FileVisitResult.CONTINUE;
                }
            });
        }
    }

    public static Path detectMyLibreLabHome(final String elementPath) {
        String prop = System.getProperty("mylibrelab.home");
        if (prop != null && !prop.isBlank()) {
            Path p = Path.of(prop);
            if (Files.isDirectory(p)) {
                return p;
            }
        }
        if (elementPath != null && !elementPath.isBlank()) {
            Path parent = Path.of(elementPath).toAbsolutePath().getParent();
            if (parent != null && Files.isDirectory(parent)) {
                return parent;
            }
        }
        return null;
    }

    private static boolean hasPortableRuntime(final Path home) {
        return home != null
                && Files.isDirectory(home.resolve(RUNTIME_DIR_NAME))
                && Files.isDirectory(home.resolve(LIB_DIR_NAME));
    }

    private static Path writeWindowsLauncher(final Path outputDir, final boolean embedded,
            final String fallbackElements) throws IOException {
        String javaCmd = embedded ? "\"%APP_HOME%\\runtime\\bin\\java.exe\"" : "javaw";
        String cp = embedded ? "\"%APP_HOME%\\lib\\*\"" : "\"%MYLIBRELAB_HOME%\\lib\\*\"";
        String elems = embedded ? "\"%APP_HOME%\\elements\"" : "\"" + fallbackElements + "\"";
        String script = "@echo off\r\n"
                + "setlocal\r\n"
                + "set \"APP_HOME=%~dp0\"\r\n"
                + "if \"%APP_HOME:~-1%\"==\"\\\" set \"APP_HOME=%APP_HOME:~0,-1%\"\r\n"
                + javaCmd + " ^\r\n"
                + "  --add-exports=java.desktop/com.sun.java.swing=ALL-UNNAMED ^\r\n"
                + "  --add-opens=java.desktop/javax.swing=ALL-UNNAMED ^\r\n"
                + "  --add-opens=java.desktop/sun.awt=ALL-UNNAMED ^\r\n"
                + "  -Dmylibrelab.acceptLicense=true ^\r\n"
                + "  -cp " + cp + " com.github.mylibrelab.MyLibreLab "
                + elems + " \"%APP_HOME%\\project\" runtime=true\r\n";
        Path bat = outputDir.resolve("start.bat");
        Files.writeString(bat, script, StandardCharsets.UTF_8);
        return bat;
    }

    private static Path writeUnixLauncher(final Path outputDir, final boolean embedded,
            final String fallbackElements) throws IOException {
        String javaCmd = embedded ? "\"$DIR/runtime/bin/java\"" : "java";
        String cp = embedded ? "\"$DIR/lib/*\"" : "\"${MYLIBRELAB_HOME:-$DIR}/lib/*\"";
        String elems = embedded ? "\"$DIR/elements\"" : "\"" + fallbackElements + "\"";
        String script = "#!/usr/bin/env bash\n"
                + "set -euo pipefail\n"
                + "DIR=\"$(cd \"$(dirname \"$0\")\" && pwd)\"\n"
                + "exec " + javaCmd + " \\\n"
                + "  --add-exports=java.desktop/com.sun.java.swing=ALL-UNNAMED \\\n"
                + "  --add-opens=java.desktop/javax.swing=ALL-UNNAMED \\\n"
                + "  --add-opens=java.desktop/sun.awt=ALL-UNNAMED \\\n"
                + "  -Dmylibrelab.acceptLicense=true \\\n"
                + "  -cp " + cp + " com.github.mylibrelab.MyLibreLab "
                + elems + " \"$DIR/project\" runtime=true\n";
        Path sh = outputDir.resolve("start.sh");
        Files.writeString(sh, script, StandardCharsets.UTF_8);
        return sh;
    }

    private static int copyDirectory(final Path source, final Path target) throws IOException {
        int[] count = {0};
        Files.walkFileTree(source, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(final Path dir, final BasicFileAttributes attrs)
                    throws IOException {
                Files.createDirectories(target.resolve(source.relativize(dir)));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(final Path file, final BasicFileAttributes attrs)
                    throws IOException {
                Files.copy(file, target.resolve(source.relativize(file)), StandardCopyOption.REPLACE_EXISTING);
                count[0]++;
                return FileVisitResult.CONTINUE;
            }
        });
        return count[0];
    }
}
