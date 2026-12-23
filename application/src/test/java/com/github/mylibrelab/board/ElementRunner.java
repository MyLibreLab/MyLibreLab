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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.Closeable;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

import javax.tools.ToolProvider;

import VisualLogic.ElementActionEvent;
import VisualLogic.ExternalIF;
import VisualLogic.variables.VS1DByte;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSDouble;
import VisualLogic.variables.VSFile;
import VisualLogic.variables.VSInteger;
import VisualLogic.variables.VSObject;
import VisualLogic.variables.VSString;

/**
 * Compiles an element of the library and runs it as the virtual machine does, without a window.
 */
final class ElementRunner implements Closeable {

    private static final Path ELEMENTS = new File("../elements").getAbsoluteFile().toPath().normalize();

    final List<String> messages = new ArrayList<>();
    private final Object instance;
    private final File diagram;
    private final Map<Integer, Object> outputs = new HashMap<>();
    private final Map<Integer, Object> inputs = new HashMap<>();
    private final Map<Integer, Integer> types = new HashMap<>();
    /** The outputs which the element has published. */
    private final Set<Integer> published = new HashSet<>();
    /** Whether the element believes that all of its pins have wires. */
    boolean wired;
    private boolean started;

    /**
     * Creates an element.
     *
     * @param source the folder of the element with the sources.
     * @param name its class.
     * @param classes an empty folder for the compiled classes.
     * @param diagram the file of the diagram, other files are relative to it.
     */
    ElementRunner(final String source, final String name, final Path classes, final File diagram) throws Exception {
        this.diagram = diagram;
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null, "-proc:none", "-nowarn",
                "-encoding", "UTF-8", "-d", classes.toString(), ELEMENTS.resolve("tools/JVSMain.java").toString(),
                ELEMENTS.resolve(source).resolve("src").resolve(name + ".java").toString()));
        ClassLoader loader = new URLClassLoader(new URL[] {classes.toUri().toURL()}, getClass().getClassLoader());
        instance = loader.loadClass(name).getConstructor().newInstance();
        Object element = Proxy.newProxyInstance(loader, new Class<?>[] {ExternalIF.class},
                (proxy, method, arguments) -> call(method.getName(), method.getReturnType(), arguments));
        Field field = instance.getClass().getField("element");
        field.set(instance, element);
        invoke("init");
    }

    private Object call(final String method, final Class<?> result, final Object[] arguments) {
        switch (method) {
            case "setPinOutputReference":
                outputs.put((Integer) arguments[0], arguments[1]);
                return null;
            case "getPinInputReference":
                return inputs.get(arguments[0]);
            case "jSetPinDataType":
                types.put((Integer) arguments[0], (Integer) arguments[1]);
                return null;
            case "notifyPin":
                published.add((Integer) arguments[0]);
                return null;
            case "hasPinWire":
                return wired;
            case "jGetProjectPath":
                return diagram.getPath();
            case "jShowMessage":
                messages.add((String) arguments[0]);
                return null;
            case "jGetSourcePath":
                return "";
            case "toString":
                return "element";
            default:
                return result == boolean.class ? Boolean.FALSE
                        : result == byte.class ? (Object) (byte) 0 : result == int.class ? (Object) 0 : null;
        }
    }

    private void invoke(final String method) throws Exception {
        try {
            instance.getClass().getMethod(method).invoke(instance);
        } catch (InvocationTargetException e) {
            throw e.getCause() instanceof Exception ? (Exception) e.getCause() : e;
        }
    }

    /** Sets a property. */
    ElementRunner set(final String name, final Object value) throws Exception {
        Field field = instance.getClass().getDeclaredField(name);
        field.setAccessible(true);
        write((VSObject) field.get(instance), value);
        return this;
    }

    private static void write(final VSObject target, final Object value) {
        if (target instanceof VSBoolean) {
            ((VSBoolean) target).setValue((Boolean) value);
        } else if (target instanceof VSInteger) {
            ((VSInteger) target).setValue((Integer) value);
        } else if (target instanceof VSDouble) {
            ((VSDouble) target).setValue((Double) value);
        } else if (target instanceof VSFile) {
            ((VSFile) target).setValue((String) value);
        } else {
            ((VSString) target).setValue((String) value);
        }
        target.setChanged(true);
    }

    /** Creates the pins of a board from its settings, like the dialog. */
    ElementRunner updatePins() throws Exception {
        return updatePins("updatePins");
    }

    /** Creates the pins of another element with one of its methods. */
    ElementRunner updatePins(final String method) throws Exception {
        java.lang.reflect.Method update = instance.getClass().getDeclaredMethod(method);
        update.setAccessible(true);
        update.invoke(instance);
        return this;
    }

    /** Connects an input which isn't a signal of the board. */
    void wire(final int pin, final VSObject value) {
        inputs.put(pin, value);
    }

    void start() throws Exception {
        if (instance instanceof BoardElement) {
            List<Signal> signals = ((BoardElement) instance).getSignals();
            for (int i = 0; i < signals.size(); i++) {
                if (signals.get(i).isInput()) {
                    inputs.put(inputPin(signals.get(i).getName()), create(signals.get(i)));
                }
            }
        }
        invoke("initInputPins");
        invoke("initOutputPins");
        started = true;
        invoke("start");
    }

    private static VSObject create(final Signal signal) {
        switch (signal.getType()) {
            case BOOL:
                return new VSBoolean(false);
            case INT:
                return new VSInteger(0);
            case FLOAT:
                return new VSDouble(0);
            case BYTES:
                return new VS1DByte(0);
            default:
                return new VSString("");
        }
    }

    private int inputPin(final String name) {
        List<Signal> signals = ((BoardElement) instance).getSignals();
        int pin = BoardElement.FIRST_OUTPUT + BoardElement.FIRST_INPUT;
        for (Signal signal : signals) {
            if (signal.isInput() && signal.getName().equals(name)) {
                return pin;
            }
            pin++;
        }
        throw new IllegalArgumentException("No input " + name + " in " + signals);
    }

    /** Changes the value at an input of a board, like an event of another element. */
    void send(final String name, final Object value) throws Exception {
        send(inputPin(name), value);
    }

    void send(final int pin, final Object value) throws Exception {
        write((VSObject) inputs.get(pin), value);
        invoke("process");
        instance.getClass().getMethod("elementActionPerformed", ElementActionEvent.class).invoke(instance,
                new ElementActionEvent(pin, null));
    }

    /** Returns whether the elements behind an output of a board have got a value. */
    boolean isPublished(final String name) {
        return published.contains(outputPin(name));
    }

    /** Returns the value at an output of a board. */
    Object get(final String name) {
        return get(outputPin(name));
    }

    private int outputPin(final String name) {
        int pin = BoardElement.FIRST_OUTPUT;
        for (Signal signal : ((BoardElement) instance).getSignals()) {
            if (!signal.isInput() && signal.getName().equals(name)) {
                return pin;
            }
            pin++;
        }
        throw new IllegalArgumentException("No output " + name);
    }

    Object get(final int pin) {
        Object value = outputs.get(pin);
        if (value instanceof VSBoolean) {
            return ((VSBoolean) value).getValue();
        }
        if (value instanceof VSInteger) {
            return ((VSInteger) value).getValue();
        }
        if (value instanceof VSDouble) {
            return ((VSDouble) value).getValue();
        }
        return ((VSString) value).getValue();
    }

    boolean isConnected() {
        return Boolean.TRUE.equals(get(0));
    }

    String getStatus() {
        return (String) get(1);
    }

    /**
     * Runs elements until a condition is true.
     *
     * @return false if it isn't true in time.
     */
    static boolean until(final double seconds, final BooleanSupplier condition, final ElementRunner... elements)
            throws Exception {
        long end = System.nanoTime() + (long) (seconds * 1e9);
        do {
            for (ElementRunner element : elements) {
                element.invoke("processClock");
            }
            if (condition.getAsBoolean()) {
                return true;
            }
            LockSupport.parkNanos(1_000_000);
        } while (System.nanoTime() < end);
        return false;
    }

    static <T> T unchecked(final Callable<T> callable) {
        try {
            return callable.call();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void close() {
        if (started) {
            unchecked(() -> {
                invoke("stop");
                return null;
            });
        }
    }
}
