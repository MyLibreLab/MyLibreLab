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

package VisualLogic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;

import javax.tools.ToolProvider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Elements such as Firmata declare an additional CLASSPATH and only load their helper classes
 * (dialogs, listeners,
 * reader threads) long after they have been instantiated.
 */
class LoaderTest {

    @TempDir
    Path bin;

    @BeforeEach
    void compilePlugin() throws IOException {
        Path src = Files.writeString(bin.resolve("Plugin.java"),
                "public class Plugin implements java.util.concurrent.Callable<String> {\n"
                        + "  public String call() { return new PluginHelper().name(); }\n}\n"
                        + "class PluginHelper { String name() { return \"helper\"; } }\n");
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null, "-proc:none", "-d",
                bin.toString(), src.toString()));
    }

    @Test
    void helperClassesCanBeLoadedAfterInstantiation() throws Exception {
        Object plugin = new Loader().loadFromUrls(new URL[] {bin.toUri().toURL()}, "Plugin");
        assertNotNull(plugin);
        assertEquals("helper", ((Callable<?>) plugin).call());
    }

    @Test
    void missingOptionalClassPathEntriesAreIgnored() throws Exception {
        Object plugin = new Loader().loadFromUrls(new URL[] {bin.toUri().toURL(), null}, "Plugin");
        assertNotNull(plugin);
    }

    @Test
    void unknownClassYieldsNull() throws Exception {
        assertNull(new Loader().loadFromUrls(new URL[] {bin.toUri().toURL()}, "DoesNotExist"));
    }

    @Test
    void elementWithMissingLibraryYieldsNullInsteadOfAborting() throws Exception {
        Files.delete(bin.resolve("PluginHelper.class"));
        Path src = Files.writeString(bin.resolve("Broken.java"),
                "public class Broken { private final PluginHelper h = new PluginHelper(); }\n"
                        + "class PluginHelper {}\n");
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null, "-proc:none", "-d",
                bin.toString(), src.toString()));
        Files.delete(bin.resolve("PluginHelper.class"));
        assertNull(new Loader().loadFromUrls(new URL[] {bin.toUri().toURL()}, "Broken"));
    }
}
