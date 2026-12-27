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

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;

class DriverManagerAsyncTest {

    @Test
    void registerDriversAsyncReturnsImmediatelyAndCompletesCleanly() {
        String driverDir = Path.of("..", "elements", "Drivers").toAbsolutePath().normalize().toString();
        DriverManager manager = new DriverManager(null);

        long startDispatch = System.nanoTime();
        CompletableFuture<Void> task = manager.registerDriversAsync(driverDir);
        long dispatchMs = (System.nanoTime() - startDispatch) / 1_000_000L;

        assertNotNull(task);
        manager.awaitDriversLoaded();
        long totalMs = (System.nanoTime() - startDispatch) / 1_000_000L;

        assertTrue(task.isDone());
        assertFalse(task.isCompletedExceptionally());
        System.out.printf("BENCHMARK DriverManager async: edtDispatch=%d ms, fullLoad=%d ms%n", dispatchMs, totalMs);
        // Dispatching onto the background thread must never stall the EDT.
        assertTrue(dispatchMs < 200, "Async dispatch took too long: " + dispatchMs + " ms");
    }
}
