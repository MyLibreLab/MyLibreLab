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

package VisualLogic;

import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.Arrays;
import java.util.Objects;

import org.tinylog.Logger;

/**
 * Instantiates elements and drivers from their own class path.
 * <p>
 * The class loaders are intentionally left open: elements load dialogs, listeners and reader
 * threads lazily, i.e. long
 * after they have been instantiated. Closing the loader early makes those loads fail with a
 * {@link NoClassDefFoundError} or {@link java.nio.channels.ClosedChannelException}. A loader
 * becomes eligible for
 * garbage collection together with the element it created.
 */
public class Loader {

    /**
     * Loads and instantiates a class from a binary directory and the shared elements directory.
     *
     * @param elementPath the root directory of the elements.
     * @param binPath the directory containing the class files of the element.
     * @param className the name of the class.
     * @return the instance or {@code null} if it could not be created.
     */
    public Object loadFromDirectory(String elementPath, String binPath, String className) {
        try {
            return loadFromUrls(new URL[] {new File(binPath).toURI().toURL(), new File(elementPath).toURI().toURL()},
                    className);
        } catch (MalformedURLException e) {
            Logger.error(e);
            return null;
        }
    }

    /**
     * Loads and instantiates a class from the given class path.
     *
     * @param urls the class path. {@code null} entries, i.e. unset optional class paths, are ignored.
     * @param className the name of the class.
     * @return the instance or {@code null} if it could not be created.
     */
    public Object loadFromUrls(URL[] urls, String className) {
        URL[] classPath = Arrays.stream(urls).filter(Objects::nonNull).toArray(URL[]::new);
        try {
            URLClassLoader loader = new URLClassLoader(classPath, Thread.currentThread().getContextClassLoader());
            return loader.loadClass(className).getDeclaredConstructor().newInstance();
        } catch (ClassNotFoundException e) {
            Logger.error("Class '{}' not found in {}", className, Arrays.toString(classPath));
        } catch (UnsupportedClassVersionError e) {
            Logger.error("'{}' was compiled for a newer Java version: {}", className, e.toString());
        } catch (ReflectiveOperationException | LinkageError e) {
            Logger.error(e, "Could not create '{}'", className);
        }
        return null;
    }
}
