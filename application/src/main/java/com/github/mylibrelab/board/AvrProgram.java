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

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.jetbrains.annotations.Nullable;

/**
 * Translates a diagram into a C program for the ATmega328P (Arduino Uno and Nano).
 *
 * <p>
 * The program repeats a cycle: it reads the inputs, evaluates all elements in the order of the data
 * flow and writes the outputs. Elements which aren't supported are errors, so a program never
 * leaves
 * something out silently.
 */
final class AvrProgram {

    private static final String NODE = "Node";
    private static final String DELAY = "CounterTimer/Delay";
    private static final String CONST = "Numerik/Const";
    private static final String INT_CONST = "Numerik/IntConst";
    private static final String INT2DBL = "Numerik/INT2DBL";
    private static final String DBL2INT = "Numerik/DBL2INT";
    private static final String ANALOG = "analog";
    private static final String FALSE = "false";
    private static final Map<String, String> ARITHMETIC = Map.of("Numerik/addierer", "+", "Numerik/subtrahierer", "-",
            "Numerik/multiplizierer", "*", "Numerik/dividierer", "/");
    private static final Map<String, String> COMPARISONS =
            Map.of("Abfragen/isGleich", "==", "Abfragen/isGroesser", ">", "Abfragen/isGroesserGleich", ">=",
                    "Abfragen/isKleiner", "<", "Abfragen/isKleinerGleich", "<=");
    /**
     * The PWM pins: timer, output compare register, bits of the control register. Timer 0 counts the
     * time.
     */
    private static final Map<String, String[]> PWM = Map.of("D9", new String[] {"1", "OCR1A", "COM1A1"}, "D10",
            new String[] {"1", "OCR1B", "COM1B1"}, "D11", new String[] {"2", "OCR2A", "COM2A1"}, "D3",
            new String[] {"2", "OCR2B", "COM2B1"});

    /** The elements which a program can contain, for the documentation and error messages. */
    static final String SUPPORTED = "Board (pins with the modes output, input, pullup, analog and pwm), Boolean Const, "
            + "And, Or, Nand, Nor, Xor, Nxor, Not, Const and Int Const, add, subtract, multiply, divide, Int2Dbl, Dbl2Int, "
            + "comparisons, Delay, nodes and decorations";

    private final Diagram diagram;
    private final StringBuilder globals = new StringBuilder();
    private final StringBuilder setup = new StringBuilder();
    private final StringBuilder inputs = new StringBuilder();
    private final StringBuilder logic = new StringBuilder();
    private final StringBuilder states = new StringBuilder();
    private final StringBuilder outputs = new StringBuilder();
    private final Set<String> timers = new LinkedHashSet<>();
    private boolean usesAdc;

    private AvrProgram(final Diagram diagram) {
        this.diagram = diagram;
    }

    /**
     * Creates the C source.
     *
     * @param diagram the diagram.
     * @param title a name for the comment at the beginning.
     * @return the source.
     * @throws BoardException if the diagram contains something which isn't supported. The message names
     *         it.
     */
    static String generate(final Diagram diagram, final String title) throws BoardException {
        return new AvrProgram(diagram).generate(title);
    }

    private static BoardException error(final String text) {
        return new BoardException(BoardException.UNSUPPORTED, text);
    }

    private String generate(final String title) throws BoardException {
        List<Diagram.Node> used = new ArrayList<>();
        for (Diagram.Node node : diagram.nodes) {
            if (isSupported(node)) {
                used.add(node);
            } else if (diagram.hasWires(node) || !node.pins.isEmpty()) {
                throw error("The element " + node + " can't run on the board. Supported are: " + SUPPORTED + ".");
            }
        }
        boards(findBoard());
        for (Diagram.Node node : sort(used)) {
            if (node.board == null) {
                evaluate(node);
            }
        }
        for (String timer : timers) {
            setup.append("1".equals(timer) ? "    TCCR1A |= _BV(WGM10); TCCR1B = _BV(CS11) | _BV(CS10);\n"
                    : "    TCCR2A |= _BV(WGM20); TCCR2B = _BV(CS22);\n");
        }
        return source(title);
    }

    private Diagram.Node findBoard() throws BoardException {
        List<Diagram.Node> boards =
                diagram.nodes.stream().filter(node -> node.board != null).collect(Collectors.toList());
        if (boards.isEmpty()) {
            throw error("The diagram has no Board element.");
        }
        if (boards.size() > 1) {
            throw error("A program is for one board, but the diagram has several: " + boards.get(0) + ", "
                    + boards.get(1));
        }
        return boards.get(0);
    }

    private static boolean isSupported(final Diagram.Node node) {
        String kind = node.kind;
        return node.board != null || gate(node) != null || ARITHMETIC.containsKey(kind) || COMPARISONS.containsKey(kind)
                || List.of(NODE, DELAY, "Boolean/const", "Boolean/NOT", CONST, INT_CONST,
                        INT2DBL, DBL2INT).contains(kind);
    }

    /** Returns AND, OR, NAND, NOR, XOR or NXOR. */
    @Nullable
    private static String gate(final Diagram.Node node) {
        String name = node.kind.replaceFirst("^Boolean/(AND|OR|NAND|NOR)[23]?$", "$1").replaceFirst("^Boolean/(N?XOR)$",
                "$1");
        return name.contains("/") || NODE.equals(name) || !name.matches("N?(AND|X?OR)") ? null : name;
    }

    /**
     * Returns the elements in the order of the data flow. A delay starts with its old value, therefore
     * it
     * may be part of a loop.
     */
    private List<Diagram.Node> sort(final List<Diagram.Node> nodes) throws BoardException {
        List<Diagram.Node> rest = new ArrayList<>(nodes);
        List<Diagram.Node> sorted = new ArrayList<>();
        while (!rest.isEmpty()) {
            List<Diagram.Node> ready = rest.stream()
                    .filter(node -> node.board != null || DELAY.equals(node.kind)
                            || diagram.wires.stream()
                                    .noneMatch(wire -> wire.target == node && rest.contains(wire.source)))
                    .collect(Collectors.toList());
            if (ready.isEmpty()) {
                throw error("There is a loop through "
                        + rest.stream().map(Diagram.Node::toString).collect(Collectors.joining(", "))
                        + ". A loop needs a Delay element.");
            }
            sorted.addAll(ready);
            rest.removeAll(ready);
        }
        return sorted;
    }

    // -------------------------------------------------------------------- pins
    private void boards(final Diagram.Node node) throws BoardException {
        List<Signal> right = node.board.stream().filter(signal -> !signal.isInput()).collect(Collectors.toList());
        List<Signal> left = node.board.stream().filter(Signal::isInput).collect(Collectors.toList());
        int firstLeft = BoardElement.FIRST_OUTPUT + right.size();
        checkWires(node, firstLeft + BoardElement.FIRST_INPUT);
        for (int i = 0; i < right.size(); i++) {
            readPin(name(node, BoardElement.FIRST_OUTPUT + i), right.get(i));
        }
        for (int i = 0; i < left.size(); i++) {
            writePin(node, firstLeft + BoardElement.FIRST_INPUT + i, left.get(i));
        }
    }

    /** The first pins of the element control the simulator or show the connection. */
    private void checkWires(final Diagram.Node node, final int firstInput) throws BoardException {
        for (Diagram.Wire wire : diagram.wires) {
            if (wire.source == node && wire.sourcePin < BoardElement.FIRST_OUTPUT) {
                throw error("The outputs connected, status and time of " + node
                        + " exist on the computer only. Remove their wires.");
            }
            if (wire.target == node && wire.targetPin < firstInput) {
                throw error("The inputs run and reset of " + node + " exist on the computer only. Remove their wires.");
            }
        }
    }

    private void readPin(final String name, final Signal signal) throws BoardException {
        Pin pin = new Pin(signal);
        if (ANALOG.equals(signal.getMode())) {
            if (pin.channel < 0) {
                throw error("The pin " + signal.getPin() + " has no analog input.");
            }
            usesAdc = true;
            line(inputs, "UNUSED int32_t " + name + " = read_adc(" + pin.channel + ");", signal.getName());
            return;
        }
        if ("pullup".equals(signal.getMode())) {
            line(setup, pin.set("PORT"), signal.getName());
        }
        line(inputs, "UNUSED bool " + name + " = PIN" + pin.port + " & _BV(" + pin.bit + ");", signal.getName());
    }

    private void writePin(final Diagram.Node node, final int index, final Signal signal) throws BoardException {
        Pin pin = new Pin(signal);
        line(setup, pin.set("DDR"), signal.getName());
        if ("pwm".equals(signal.getMode())) {
            String[] timer = PWM.get(signal.getPin());
            if (timer == null) {
                throw error("Programs support PWM at D3, D9, D10 and D11, not at " + signal.getPin() + ".");
            }
            timers.add(timer[0]);
            line(setup, "TCCR" + timer[0] + "A |= _BV(" + timer[2] + ");", "");
            line(outputs, timer[1] + " = duty(" + input(node, index, Diagram.Type.FLOAT, "0") + ");",
                    signal.getName());
        } else {
            line(outputs, "if (" + input(node, index, Diagram.Type.BOOL, FALSE) + ") " + pin.set("PORT") + " else PORT"
                    + pin.port + " &= (uint8_t) ~_BV(" + pin.bit + ");", signal.getName());
        }
    }

    /** The port of an Arduino pin. */
    private static final class Pin {
        final char port;
        final int bit;
        final int channel;

        Pin(final Signal signal) throws BoardException {
            String name = signal.getPin();
            boolean analog = name.matches("A[0-7]");
            int number = analog || name.matches("D(\\d|1[0-3])") ? Integer.parseInt(name.substring(1)) : -1;
            if (number < 0 || signal.getMode().isEmpty()) {
                throw error(
                        "A program for the ATmega328P can't use the signal " + signal.getName() + " at \"" + name + "\""
                                + ". It needs a pin D0 to D13 or A0 to A7 in the list of pins.");
            }
            if (analog && number > 5 && !ANALOG.equals(signal.getMode())) {
                throw error("The pin " + name + " is an analog input only.");
            }
            channel = analog ? number : -1;
            boolean portB = !analog && number >= 8;
            char digital = portB ? 'B' : 'D';
            port = analog ? 'C' : digital;
            bit = portB ? number - 8 : number;
        }

        /** Returns the statement which sets the bit of the pin in a register. */
        String set(final String register) {
            return register + port + " |= _BV(" + bit + ");";
        }
    }

    // ---------------------------------------------------------------- elements
    private static String name(final Diagram.Node node, final int pin) {
        return "e" + node.id + "_" + pin;
    }

    /** Returns the expression for an input pin. */
    private String input(final Diagram.Node node, final int pin, final Diagram.Type expected,
            @Nullable final String open)
            throws BoardException {
        Diagram.Wire wire = diagram.into(node, pin);
        if (wire == null) {
            if (open == null) {
                throw error("An input of " + node + " isn't connected.");
            }
            return open;
        }
        Diagram.Type actual = output(wire.source, wire.sourcePin);
        if (expected != Diagram.Type.OTHER && actual != expected) {
            throw error(node + " expects " + expected + " but gets " + actual + " from " + wire.source + ".");
        }
        return name(wire.source, wire.sourcePin);
    }

    private Diagram.Type output(final Diagram.Node node, final int pin) throws BoardException {
        Diagram.Type type = infer(node, pin, new HashSet<>());
        if (type == Diagram.Type.OTHER) {
            throw error("The type of an output of " + node
                    + " is unknown or not supported. Programs use boolean, integer and double.");
        }
        return type;
    }

    /**
     * Returns the type of an output. It follows from the elements and not from the colours of the
     * wires,
     * because the editor doesn't know the types in a loop.
     */
    private Diagram.Type infer(final Diagram.Node node, final int pin, final Set<Diagram.Node> visited) {
        if (node.board != null) {
            return pin < node.pins.size() ? node.pins.get(pin) : Diagram.Type.OTHER;
        }
        if (gate(node) != null || COMPARISONS.containsKey(node.kind) || node.kind.startsWith("Boolean/")) {
            return Diagram.Type.BOOL;
        }
        if (!visited.add(node)) {
            return Diagram.Type.OTHER;
        }
        switch (node.kind) {
            case CONST, INT2DBL:
                return Diagram.Type.FLOAT;
            case INT_CONST, DBL2INT:
                return Diagram.Type.INT;
            default:
                return widest(node, visited);
        }
    }

    /** Returns the type of the result if an element combines or passes on its inputs. */
    private Diagram.Type widest(final Diagram.Node node, final Set<Diagram.Node> visited) {
        Set<Diagram.Type> types = EnumSet.noneOf(Diagram.Type.class);
        for (Diagram.Wire wire : diagram.wires) {
            if (wire.target == node) {
                types.add(infer(wire.source, wire.sourcePin, visited));
            }
        }
        for (Diagram.Type type : List.of(Diagram.Type.FLOAT, Diagram.Type.INT, Diagram.Type.BOOL)) {
            if (types.contains(type)) {
                return type;
            }
        }
        return Diagram.Type.OTHER;
    }

    private Diagram.Type inputType(final Diagram.Node node, final int pin) throws BoardException {
        Diagram.Wire wire = diagram.into(node, pin);
        return wire == null ? Diagram.Type.OTHER : output(wire.source, wire.sourcePin);
    }

    private void evaluate(final Diagram.Node node) throws BoardException {
        String gate = gate(node);
        String result = name(node, 0);
        if (gate != null) {
            assign(node, Diagram.Type.BOOL, gate(node, gate));
        } else if (ARITHMETIC.containsKey(node.kind)) {
            arithmetic(node);
        } else if (COMPARISONS.containsKey(node.kind)) {
            Diagram.Type type = inputType(node, 1);
            assign(node, Diagram.Type.BOOL,
                    input(node, 1, type, null) + " " + COMPARISONS.get(node.kind) + " " + input(node, 2, type, null));
        } else if (NODE.equals(node.kind)) {
            split(node);
        } else if (DELAY.equals(node.kind)) {
            delay(node, result);
        } else {
            simple(node);
        }
    }

    private void simple(final Diagram.Node node) throws BoardException {
        switch (node.kind) {
            case "Boolean/const":
                assign(node, Diagram.Type.BOOL, String.valueOf(node.properties.get(0)));
                break;
            case "Boolean/NOT":
                assign(node, Diagram.Type.BOOL, "!" + input(node, 1, Diagram.Type.BOOL, FALSE));
                break;
            case CONST:
                double value = (Double) node.properties.get(0);
                if (Math.abs(value) > Float.MAX_VALUE || Double.isNaN(value)) {
                    throw error("The value of " + node + " is outside the range of the board.");
                }
                assign(node, Diagram.Type.FLOAT, number(value));
                break;
            case INT_CONST:
                assign(node, Diagram.Type.INT, node.properties.get(0) + "L");
                break;
            case INT2DBL:
                assign(node, Diagram.Type.FLOAT, "(float) " + input(node, 1, Diagram.Type.INT, "0"));
                break;
            default:
                assign(node, Diagram.Type.INT, "to_int(" + input(node, 1, Diagram.Type.FLOAT, "0") + ")");
                break;
        }
    }

    private String gate(final Diagram.Node node, final String gate) throws BoardException {
        if (node.properties.size() > 1 && !Integer.valueOf(0).equals(node.properties.get(1))) {
            throw error("The gate delay of " + node + " isn't supported. Set it to 0 or use a Delay element.");
        }
        String operator = gate.endsWith("AND") ? " && " : " || ";
        if (gate.endsWith("XOR")) {
            operator = " != ";
        }
        List<String> terms = new ArrayList<>();
        for (int pin = 1; pin < node.pins.size(); pin++) {
            terms.add(input(node, pin, Diagram.Type.BOOL, FALSE));
        }
        String expression = String.join(operator, terms);
        return gate.startsWith("N") ? "!(" + expression + ")" : expression;
    }

    private void arithmetic(final Diagram.Node node) throws BoardException {
        Diagram.Type type = output(node, 0);
        for (int pin = 1; pin <= 2; pin++) {
            if (inputType(node, pin) == Diagram.Type.BOOL) {
                throw error(node + " can't calculate with a boolean value.");
            }
        }
        String a = input(node, 1, Diagram.Type.OTHER, "0");
        String b = input(node, 2, Diagram.Type.OTHER, "0");
        String operator = ARITHMETIC.get(node.kind);
        if (type == Diagram.Type.FLOAT) {
            assign(node, type, "(float) " + a + " " + operator + " (float) " + b);
        } else if ("/".equals(operator)) {
            assign(node, type, "divide(" + a + ", " + b + ")");
        } else {
            assign(node, type, "limit((int64_t) " + a + " " + operator + " " + b + ")");
        }
    }

    private void split(final Diagram.Node node) throws BoardException {
        List<String> sources = new ArrayList<>();
        Diagram.Type type = Diagram.Type.OTHER;
        for (int pin = 0; pin < node.pins.size(); pin++) {
            if (diagram.into(node, pin) != null) {
                type = inputType(node, pin);
                sources.add(input(node, pin, type, null));
            }
        }
        if (sources.isEmpty() || sources.size() > 1 && type != Diagram.Type.BOOL) {
            throw error("A node needs one input, or several boolean ones.");
        }
        for (Diagram.Wire wire : diagram.wires) {
            if (wire.source == node) {
                line(logic, type.code + " " + name(node, wire.sourcePin) + " = " + String.join(" || ", sources) + ";",
                        "node");
            }
        }
    }

    /**
     * Passes the latest value on when the interval since the first change has passed, like the element.
     */
    private void delay(final Diagram.Node node, final String result) throws BoardException {
        Diagram.Type type = inputType(node, 1);
        if (type == Diagram.Type.OTHER) {
            throw error("The input of " + node + " isn't connected.");
        }
        String last = result + "_last";
        String since = result + "_since";
        String active = result + "_active";
        String value = input(node, 1, type, null);
        line(globals, "static " + type.code + " " + result + ", " + last + ";", node.label);
        line(globals, "static uint32_t " + since + "; static bool " + active + " = true;", "");
        line(states, "if (" + value + " != " + last + ") {", node.label);
        line(states, "    " + last + " = " + value + ";", "");
        line(states, "    if (!" + active + ") { " + active + " = true; " + since + " = now; }", "");
        line(states, "}", "");
        line(states, "if (" + active + " && now - " + since + " >= " + node.properties.get(0) + "UL) {", "");
        line(states, "    " + result + " = " + value + "; " + active + " = false;", "");
        line(states, "}", "");
    }

    private void assign(final Diagram.Node node, final Diagram.Type type, final String expression) {
        line(logic, "UNUSED " + type.code + " " + name(node, 0) + " = " + expression + ";", node.label);
    }

    private static String number(final double value) {
        return String.format(Locale.ROOT, "%.8ef", value);
    }

    private static void line(final StringBuilder target, final String code, final String comment) {
        if (!code.isEmpty()) {
            target.append("    ").append(code);
            if (!comment.isBlank()) {
                target.append(" // ").append(comment.replaceAll("[^\\x20-\\x7E]", "?").replace('\\', '/'));
            }
            target.append('\n');
        }
    }

    private String source(final String title) {
        Map<String, String> parts = new HashMap<>();
        parts.put("TITLE", title.replaceAll("[^\\x20-\\x7E]", "?").replace("*/", "* /").replace('\\', '/'));
        parts.put("GLOBALS", globals.toString().replaceAll("(?m)^ {4}", ""));
        if (usesAdc) {
            line(setup, "ADMUX = _BV(REFS0);", "reference: supply voltage");
            line(setup, "ADCSRA = _BV(ADEN) | _BV(ADPS2) | _BV(ADPS1) | _BV(ADPS0);", "");
        }
        parts.put("SETUP", setup.toString());
        parts.put("CYCLE", (inputs.toString() + logic + outputs + states).replaceAll("(?m)^", "    ").stripTrailing());
        String result = template();
        for (Map.Entry<String, String> part : parts.entrySet()) {
            result = result.replace("@" + part.getKey() + "@", part.getValue());
        }
        return result;
    }

    private static String template() {
        try (InputStream stream = AvrProgram.class.getResourceAsStream("program.c.txt")) {
            return new String(stream.readAllBytes(), StandardCharsets.US_ASCII).replace("\r\n", "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
