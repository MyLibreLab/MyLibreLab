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
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.tinylog.Logger;

class MyOpenLabDriver {

    public String driverName = "";
    public String driverPath = "";
    public Object owner = null;
    public MyOpenLabDriverIF driver;

    public MyOpenLabDriver(String driverName, String driverPath) {
        this.driverName = driverName;
        this.driverPath = driverPath;

        DriverInfo info = Tools.openDriverInfo(new File(driverPath));

        if (info != null) {
            Loader loader = new Loader();
            try {
                URL url1 = new File(driverPath + info.classpath).toURI().toURL();
                URL url2 = info.Jar == null ? null : new File(driverPath + info.Jar).toURI().toURL();

                driver = (MyOpenLabDriverIF) loader.loadFromUrls(new URL[] {url1, url2}, info.Classe);
                if (driver != null) {
                    Logger.info("Driver loaded: {}", driverName);
                } else {
                    Logger.error("Driver could not be loaded: {}", driverName);
                }
            } catch (MalformedURLException ex) {
                org.tinylog.Logger.error(ex);
            }
        }
    }
}


public class DriverManager {

    /**
     * Former names of drivers which may still be requested by user defined elements.
     */
    private static final Map<String, String> DRIVER_ALIASES = Map.of("myopenlab.rs232_jssc", "MyOpenLab.RS232");

    // Holds all registered drivers.
    private final ArrayList<MyOpenLabDriver> drivers = new ArrayList<MyOpenLabDriver>();
    private final FrameMain frameCircuit;
    private volatile CompletableFuture<Void> loadingTask = CompletableFuture.completedFuture(null);

    public DriverManager(FrameMain frameCircuit) {
        this.frameCircuit = frameCircuit;
    }

    /**
     * Discovers and registers hardware drivers from {@code driverPath} on a background daemon
     * thread so window startup does not block the Swing EDT. Any call to {@link #openDriver} or
     * {@link #closeDriver} waits transparently until background registration finishes.
     */
    public CompletableFuture<Void> registerDriversAsync(final String driverPath) {
        CompletableFuture<Void> task = CompletableFuture.runAsync(() -> {
            List<Path> found = Tools.listDrivers(driverPath);
            for (Path driver : found) {
                registerDriver(driver);
            }
        }, r -> {
            Thread t = new Thread(r, "mylibrelab-driver-loader");
            t.setDaemon(true);
            t.start();
        });
        this.loadingTask = task;
        return task;
    }

    /** Blocks until any asynchronous driver loading initiated at startup has completed. */
    public void awaitDriversLoaded() {
        CompletableFuture<Void> task = this.loadingTask;
        if (task != null && !task.isDone()) {
            task.join();
        }
    }

    private synchronized MyOpenLabDriver findDriverLocked(String name) {
        String driverName = DRIVER_ALIASES.getOrDefault(name.toLowerCase(Locale.ROOT), name);
        MyOpenLabDriver d;
        for (int i = 0; i < drivers.size(); i++) {
            d = drivers.get(i);
            if (d.driverName.equalsIgnoreCase(driverName)) {
                return d;
            }
        }
        return null;
    }

    private MyOpenLabDriver findDriver(String name) {
        awaitDriversLoaded();
        return findDriverLocked(name);
    }

    // -------------- Public ---------------------------------------------
    /*
     * If result = null : Driver not found or already Opened from another Component
     */
    public synchronized MyOpenLabDriverIF openDriver(Element element, String driverName, ArrayList args) {

        MyOpenLabDriver driver = findDriver(driverName);
        if (driver == null || driver.driver == null) {
            Logger.error("Driver '{}' is not available", driverName);
            return null;
        }
        if (driver.owner != element) {
            driver.owner = element;
            driver.driver.driverStart(args);
            return driver.driver;
        }
        return null;
    }

    public synchronized void closeDriver(Element element, String driverName) {
        MyOpenLabDriver driver = findDriver(driverName);
        if (driver != null && driver.owner != null) {
            if (driver.owner == element) {
                driver.driver.driverStop();
                driver.owner = null;
            }
        }
    }

    /*
     * if Result = true anithing OK and Driver registred! if Result = false : driver
     * already registred
     */

    public synchronized boolean registerDriver(Path file) {
        String driverName = file.getFileName().toString();

        MyOpenLabDriver d = findDriverLocked(driverName);
        if (d == null) {
            drivers.add(new MyOpenLabDriver(driverName, file.toString()));
            return true;
        } else {
            return false;
        }
    }
}
