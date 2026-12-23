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

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.jetbrains.annotations.Nullable;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * What a board or simulator says about itself: its name and its signals.
 */
public final class BoardDescription {

    private static final String PWM = "pwm";
    /** The pin modes of a pin list, see {@link #ofPins(String)}. */
    private static final List<String> MODES = List.of("output", "input", "pullup", "analog", PWM);
    private static final Pattern PIN = Pattern.compile("([^:]+):\\s*(\\w+)\\s+(\\w+)");
    private static final String FORMAT = "board-link-description/";
    private static final String KEY_FORMAT = "format";
    private static final String KEY_SIGNALS = "signals";
    private static final String KEY_DESCRIPTION = "description";

    private final JSONObject json;
    private final List<Signal> signals;

    BoardDescription(final JSONObject json) throws BoardException {
        this.json = json;
        if (!json.optString(KEY_FORMAT).startsWith(FORMAT)) {
            throw new BoardException(BoardException.SETTINGS, "This isn't the description of a board.");
        }
        List<Signal> list = new ArrayList<>();
        JSONArray items = json.optJSONArray(KEY_SIGNALS);
        for (int i = 0; items != null && i < items.length(); i++) {
            Signal signal = new Signal(items.getJSONObject(i));
            for (Signal other : list) {
                if (other.getName().equals(signal.getName()) && other.isInput() == signal.isInput()) {
                    throw new BoardException(BoardException.SETTINGS, "There are two signals " + signal);
                }
            }
            list.add(signal);
        }
        signals = Collections.unmodifiableList(list);
    }

    /**
     * Reads a saved description.
     *
     * @param text the description or an empty string.
     * @return the description, without signals if the text is empty.
     * @throws BoardException if the text isn't a description.
     */
    public static BoardDescription parse(final String text) throws BoardException {
        try {
            return new BoardDescription(
                    text.isBlank() ? new JSONObject().put(KEY_FORMAT, FORMAT + 1) : new JSONObject(text));
        } catch (JSONException e) {
            throw new BoardException(BoardException.SETTINGS,
                    "The description of the board is damaged: " + e.getMessage());
        }
    }

    /**
     * Creates the description of a board whose pins are used by the diagram.
     *
     * @param text one pin per line or separated by semicolons, for example {@code led: D13 output}. The
     *        modes are output, input, pullup, analog and pwm.
     * @return the description. Output and pwm pins are inputs of the element.
     * @throws BoardException if a line can't be understood.
     */
    public static BoardDescription ofPins(final String text) throws BoardException {
        JSONArray signals = new JSONArray();
        List<String> used = new ArrayList<>();
        for (String line : text.split("[;\\r\\n]+")) {
            if (line.isBlank()) {
                continue;
            }
            Matcher matcher = PIN.matcher(line.trim());
            String mode = matcher.matches() ? matcher.group(3).toLowerCase(Locale.ROOT) : "";
            if (!MODES.contains(mode)) {
                throw new BoardException(BoardException.SETTINGS, "\"" + line.trim()
                        + "\" isn't a pin. Write for example \"led: D13 output\"; the modes are "
                        + String.join(", ", MODES) + ".");
            }
            String pin = matcher.group(2).toUpperCase(Locale.ROOT);
            if (used.contains(pin)) {
                throw new BoardException(BoardException.SETTINGS, "The pin " + pin + " is used twice.");
            }
            used.add(pin);
            JSONObject signal = new JSONObject().put("name", matcher.group(1).trim()).put("pin", pin).put("mode", mode);
            boolean written = "output".equals(mode) || PWM.equals(mode);
            signal.put("direction", written ? "in" : "out").put("type", "bool");
            if (PWM.equals(mode)) {
                signal.put("type", "float").put("min", 0).put("max", 1).put(KEY_DESCRIPTION, "Duty cycle 0..1");
            } else if ("analog".equals(mode)) {
                signal.put("type", "int").put(KEY_DESCRIPTION, "Reading of the analog to digital converter");
            }
            signals.put(signal);
        }
        return new BoardDescription(new JSONObject().put(KEY_FORMAT, FORMAT + 1).put(KEY_SIGNALS, signals));
    }

    /**
     * Creates a description which consists of signals only.
     */
    public static BoardDescription ofSignals(final List<Signal> signals) throws BoardException {
        return parse("").withSignals(signals);
    }

    /**
     * Returns this description with other signals.
     */
    public BoardDescription withSignals(final List<Signal> others) throws BoardException {
        JSONArray array = new JSONArray();
        others.forEach(signal -> array.put(signal.toJson()));
        return new BoardDescription(new JSONObject(json.toString()).put(KEY_SIGNALS, array));
    }

    /**
     * Returns a title such as "Arduino Uno I/O (Arduino Uno)".
     */
    public String getTitle() {
        String title = json.optString("title");
        JSONObject board = json.optJSONObject("board");
        return board == null ? title : title + " (" + board.optString("name") + ")";
    }

    public List<Signal> getSignals() {
        return signals;
    }

    /**
     * Finds a signal.
     *
     * @param name the name.
     * @param input the direction, because an input and an output can have the same name.
     * @return the signal or null.
     */
    @Nullable
    public Signal find(final String name, final boolean input) {
        for (Signal signal : signals) {
            if (signal.getName().equals(name) && signal.isInput() == input) {
                return signal;
            }
        }
        return null;
    }

    JSONObject getUart() {
        JSONObject uart = json.optJSONObject("uart");
        return uart == null ? new JSONObject() : uart;
    }

    /**
     * Returns the time after which the server switches off the drives if it isn't asked, or 0.
     */
    double getWatchdogSeconds() {
        return Math.max(0, json.optDouble("watchdog_s", 0));
    }

    /**
     * Returns a text which changes with the described mechanism, or an empty string.
     */
    public String getFingerprint() {
        return json.optString("fingerprint");
    }

    /**
     * Compares the units with those of the same signals in another description. A different unit isn't a
     * matter of taste: a target of 90 degrees would become one of 90 radians.
     *
     * @param latest the description sent by the board.
     * @throws BoardException if one has changed.
     */
    void checkUnits(final BoardDescription latest) throws BoardException {
        for (Signal signal : signals) {
            Signal found = latest.find(signal.getName(), signal.isInput());
            if (found != null && !found.getUnit().equals(signal.getUnit())) {
                throw new BoardException(BoardException.SETTINGS, "The unit of " + signal.getName() + " is "
                        + unit(found) + " now, but the diagram was made for " + unit(signal)
                        + ". Read the signals again in the setup and check the diagram.");
            }
        }
    }

    private static String unit(final Signal signal) {
        return signal.getUnit().isEmpty() ? "\"no unit\"" : signal.getUnit();
    }

    /**
     * Returns the text to save.
     */
    public String toText() {
        return json.toString();
    }

    /**
     * Combines this description with a new one, so the connected pins of an element keep their places.
     *
     * <p>
     * Known signals stay in their order, new ones follow. Signals which don't exist any more remain as
     * long as they or a later one are connected.
     *
     * @param latest the new description.
     * @param used the signals of this description which are connected in the diagram.
     * @return the combined description.
     * @throws BoardException if the type of a connected signal has changed.
     */
    public BoardDescription update(final BoardDescription latest, final Collection<Signal> used)
            throws BoardException {
        JSONArray merged = new JSONArray();
        for (boolean input : new boolean[] {false, true}) {
            keepPlaces(latest, used, input, merged);
            for (Signal signal : latest.signals) {
                if (signal.isInput() == input && find(signal.getName(), input) == null) {
                    merged.put(signal.toJson());
                }
            }
        }
        return new BoardDescription(new JSONObject(latest.json.toString()).put(KEY_SIGNALS, merged));
    }

    private void keepPlaces(final BoardDescription latest, final Collection<Signal> used, final boolean input,
            final JSONArray merged) throws BoardException {
        List<Signal> old = signals.stream().filter(s -> s.isInput() == input).collect(Collectors.toList());
        int last = old.size() - 1;
        while (last >= 0 && !used.contains(old.get(last))) {
            last--;
        }
        for (int i = 0; i < old.size(); i++) {
            Signal signal = old.get(i);
            Signal found = latest.find(signal.getName(), input);
            if (found != null && found.getType() != signal.getType() && used.contains(signal)) {
                throw new BoardException(BoardException.SETTINGS, "The type of " + signal.getName()
                        + " has changed. Remove its wire before the description is updated.");
            }
            if (found != null) {
                merged.put(found.toJson());
            } else if (i <= last) {
                merged.put(new JSONObject(signal.toJson().toString()).put(KEY_DESCRIPTION, "does not exist any more"));
            }
        }
    }

    /**
     * Returns the signals of this description which another one doesn't have.
     */
    public List<Signal> missingIn(final BoardDescription other) {
        List<Signal> missing = new ArrayList<>();
        for (Signal signal : signals) {
            Signal found = other.find(signal.getName(), signal.isInput());
            if (found == null || found.getType() != signal.getType()) {
                missing.add(signal);
            }
        }
        return missing;
    }
}
