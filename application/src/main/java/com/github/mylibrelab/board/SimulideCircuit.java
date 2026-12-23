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

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jetbrains.annotations.Nullable;

/**
 * A circuit of SimulIDE (*.sim1, *.sim2) and its connection with MyLibreLab.
 *
 * <p>
 * The file of the user is never changed. A copy gets an additional part, the bridge, which measures
 * and drives pins, operates other parts and forwards the serial interface.
 */
final class SimulideCircuit {

    /** The name of the added part. */
    static final String BRIDGE = "MyLibreLab";
    /** The file in the folder of a run. */
    static final String COPY = "circuit.sim1";
    static final String BRIDGE_ID = BRIDGE + "-90000";
    /**
     * The numbers of added parts have five digits, because SimulIDE finds linked parts by a part of the
     * name.
     */
    private static final int FIRST_ID = 90001;
    private static final int GRID = 8;

    private static final String MEASURED_PIN = "PORTM";
    private static final String TYPE = "itemtype";
    private static final String ID = "CircId";
    private static final String LABEL = "label";
    private static final String POSITION = "Pos";
    private static final String POINTS = "pointList";
    private static final String START = "startpinid";
    private static final String END = "endpinid";
    private static final String CONNECTOR = "Connector";
    private static final String PROGRAM = "Program";

    /**
     * A board which SimulIDE simulates.
     */
    enum Board {
        UNO("arduino-uno", "Arduino Uno", "Uno", 6),
        NANO("arduino-nano", "Arduino Nano", "Nano", 8),
        MEGA("arduino-mega", "Arduino Mega 2560", "Mega", 16);

        final String id;
        final String title;
        final String type;
        private final int analogPins;

        Board(final String id, final String title, final String type, final int analogPins) {
            this.id = id;
            this.title = title;
            this.type = type;
            this.analogPins = analogPins;
        }

        /**
         * Returns the pin of the part for a name such as D13 or A0, or null.
         */
        @Nullable
        String pin(final String name) {
            Matcher matcher = Pattern.compile("([DA])(\\d{1,2})").matcher(name.toUpperCase(Locale.ROOT));
            if (!matcher.matches()) {
                return null;
            }
            int number = Integer.parseInt(matcher.group(2));
            if ("A".equals(matcher.group(1))) {
                return number < analogPins ? "A" + number : null;
            }
            int digitalPins = this == MEGA ? 54 : 14;
            return number < digitalPins ? String.valueOf(number) : null;
        }

        /**
         * Returns the name for a pin of the part or null if it isn't a signal, e.g. for GND.
         */
        @Nullable
        String name(final String pin) {
            String name = pin.matches("\\d+") ? "D" + pin : pin;
            return pin.equals(pin(name)) ? name : null;
        }
    }

    /** A line of the file with its attributes. Other lines are kept as they are. */
    private static final class Line {
        private final String text;
        private final String tag;
        private final String end;
        private final Map<String, String> attributes = new LinkedHashMap<>();

        Line(final String text) {
            this.text = text;
            String content = text.trim();
            tag = List.of("item", "mainCompProps").stream()
                    .filter(name -> content.startsWith("<" + name + " ") && content.endsWith(">")).findFirst()
                    .orElse("");
            end = content.endsWith("/>") ? "/" : "";
            if (!tag.isEmpty()) {
                readAttributes(content);
            }
        }

        private void readAttributes(final String content) {
            int equals = content.indexOf("=\"");
            while (equals >= 0) {
                int close = content.indexOf('"', equals + 2);
                if (close < 0) {
                    return;
                }
                attributes.put(content.substring(content.lastIndexOf(' ', equals) + 1, equals),
                        content.substring(equals + 2, close));
                equals = content.indexOf("=\"", close + 1);
            }
        }

        String get(final String name) {
            return attributes.getOrDefault(name, "");
        }

        @Override
        public String toString() {
            if (tag.isEmpty()) {
                return text;
            }
            return "<" + tag + " " + attributes.entrySet().stream().map(e -> e.getKey() + "=\"" + e.getValue() + "\"")
                    .collect(Collectors.joining(" ")) + " " + end + ">";
        }
    }

    /**
     * A part which is operated by MyLibreLab.
     */
    static final class Part {
        final String type;
        final int link;
        private final Line line;

        private Part(final String type, final int link, final Line line) {
            this.type = type;
            this.link = link;
            this.line = line;
        }

        boolean has(final String property) {
            return line.attributes.containsKey(property);
        }

        String get(final String property) {
            return line.get(property);
        }
    }

    private final File file;
    private final List<Line> lines = new ArrayList<>();
    private final Board board;
    private final Line boardLine;
    private final List<String> measured = new ArrayList<>();
    private final List<String> driven = new ArrayList<>();
    private final Map<String, Part> linked = new LinkedHashMap<>();
    /** The pins of the bridge and the names of the nets. */
    private final Map<String, String> nets = new LinkedHashMap<>();
    private int nextId = FIRST_ID;

    /**
     * Reads a circuit.
     *
     * @param file the file of the user.
     * @throws BoardException if there is no board in it.
     */
    SimulideCircuit(final File file) throws BoardException {
        this.file = file;
        String text;
        try {
            text = Files.readString(file.toPath());
        } catch (IOException e) {
            throw new BoardException(BoardException.SIMULATOR, "The file " + file + " can't be read.");
        }
        if (!text.contains("<circuit")) {
            throw new BoardException(BoardException.SIMULATOR, file.getName() + " isn't a circuit of SimulIDE.");
        }
        text.lines().forEach(line -> lines.add(new Line(line)));
        Board found = null;
        Line foundLine = null;
        for (Line line : items()) {
            for (Board candidate : Board.values()) {
                if ("Subcircuit".equals(line.get(TYPE)) && type(line).equals(candidate.type)) {
                    if (found != null) {
                        throw new BoardException(BoardException.SIMULATOR,
                                file.getName() + " contains more than one board.");
                    }
                    found = candidate;
                    foundLine = line;
                }
            }
        }
        if (found == null) {
            throw new BoardException(BoardException.SIMULATOR, file.getName() + " contains no board. Supported are "
                    + Stream.of(Board.values()).map(known -> known.title).collect(Collectors.joining(", ")) + ".");
        }
        board = found;
        boardLine = foundLine;
    }

    /**
     * Returns true if a schematic belongs to SimulIDE.
     */
    static boolean isCircuit(final File file) {
        String name = file.getName().toLowerCase(Locale.ROOT);
        return name.endsWith(".sim1") || name.endsWith(".sim2");
    }

    Board getBoard() {
        return board;
    }

    /**
     * Returns the types of the parts which don't belong to the program SimulIDE and aren't stored next
     * to the
     * circuit.
     */
    Set<String> getInstalledTypes() {
        Set<String> result = new LinkedHashSet<>();
        for (Line line : items()) {
            String type = type(line);
            if (List.of("Subcircuit", "MCU").contains(line.get(TYPE)) && Stream.of(type, "data/" + type)
                    .noneMatch(name -> new File(file.getParentFile(), name).exists())) {
                result.add(type);
            }
        }
        // The controller of a board belongs to another set of parts than the board.
        String controller = mainProperties() == null ? "" : mainProperties().get("MainCompId");
        if (result.contains(board.type) && controller.contains("-")) {
            result.add(controller.substring(0, controller.lastIndexOf('-')));
        }
        return result;
    }

    /** Returns the settings of the controller, which follow the line of the board. */
    @Nullable
    private Line mainProperties() {
        int index = lines.indexOf(boardLine) + 1;
        return index < lines.size() && "mainCompProps".equals(lines.get(index).tag) ? lines.get(index) : null;
    }

    private List<Line> items() {
        return lines.stream().filter(line -> "item".equals(line.tag)).collect(Collectors.toList());
    }

    private static String type(final Line line) {
        String id = line.get(ID);
        return id.contains("-") ? id.substring(0, id.lastIndexOf('-')) : id;
    }

    private Line find(final String label, final Set<String> types) throws BoardException {
        List<Line> found = items().stream().filter(line -> types.isEmpty() || types.contains(line.get(TYPE)))
                .filter(line -> label.equals(line.get(LABEL)) || label.equals(line.get(ID)))
                .collect(Collectors.toList());
        if (found.size() != 1) {
            throw new BoardException(BoardException.SIMULATOR, file.getName() + " contains "
                    + (found.isEmpty() ? "no" : "more than one") + " part with the label " + label + ".");
        }
        return found.get(0);
    }

    /**
     * Returns the labels of the parts of a type.
     */
    List<String> labels(final String... types) {
        return items().stream().filter(line -> List.of(types).contains(line.get(TYPE)))
                .map(line -> line.get(line.get(LABEL).isEmpty() ? ID : LABEL)).collect(Collectors.toList());
    }

    /**
     * Returns the names of the pins of the board which have a wire.
     */
    List<String> wiredPins() {
        List<String> result = new ArrayList<>();
        String prefix = boardLine.get(ID) + "-";
        for (Line line : items()) {
            for (String end : new String[] {START, END}) {
                String pin = line.get(end);
                String name = pin.startsWith(prefix) ? board.name(pin.substring(prefix.length())) : null;
                if (name != null) {
                    result.add(name);
                }
            }
        }
        result.sort(java.util.Comparator.comparing((String name) -> name.charAt(0) == 'A')
                .thenComparing(name -> Integer.parseInt(name.substring(1))));
        return result;
    }

    // ------------------------------------------------------------------------- the bridge

    private String boardPin(final String name) throws BoardException {
        String pin = board.pin(name);
        if (pin == null) {
            throw new BoardException(BoardException.SIMULATOR, "The " + board.title + " has no pin " + name + ".");
        }
        return boardLine.get(ID) + "-" + pin;
    }

    /**
     * Measures a pin of the board.
     *
     * @param name the pin, for example D13.
     * @return the number of the measurement.
     */
    int measurePin(final String name) throws BoardException {
        return add(MEASURED_PIN, measured, boardPin(name));
    }

    /**
     * Measures at a probe.
     *
     * @param label the label of the probe.
     * @return the number of the measurement.
     */
    int measureProbe(final String label) throws BoardException {
        return add(MEASURED_PIN, measured, find(label, Set.of("Probe")).get(ID) + "-inpin");
    }

    /**
     * Drives a pin of the board.
     *
     * @param name the pin, or RST for the reset.
     * @return the number of the driven pin.
     */
    int drivePin(final String name) throws BoardException {
        String pin = "RST".equals(name) ? boardLine.get(ID) + "-RST" : boardPin(name);
        int known = driven.indexOf(pin);
        return known >= 0 ? known : add("PORTD", driven, pin);
    }

    /** Connects the serial interface of the board. */
    private void connectUart() throws BoardException {
        attach("PORTURXD", boardPin("D1"));
        attach("PORTUTXD", boardPin("D0"));
    }

    private int add(final String port, final List<String> pins, final String pin) {
        pins.add(pin);
        attach(port + (pins.size() - 1), pin);
        return pins.size() - 1;
    }

    /**
     * Prepares a part to be operated.
     *
     * @param label the label of the part.
     * @return the part.
     */
    Part link(final String label) throws BoardException {
        Part known = linked.get(label);
        if (known != null) {
            return known;
        }
        Line line = find(label, Set.of());
        String old = line.get(ID);
        for (Line other : items()) {
            if (List.of(other.get("Links").split(",")).contains(old)) {
                throw new BoardException(BoardException.SIMULATOR,
                        label + " is already operated by " + other.get(ID) + " of the circuit.");
            }
        }
        String type = line.get(TYPE);
        if ("Push".equals(type)) {
            // Only a switch can be operated from outside. Both have the same pins.
            type = "Switch";
            line.attributes.put(TYPE, type);
        }
        String id = type + "-" + nextId++;
        line.attributes.put(ID, id);
        for (Line other : items()) {
            for (String end : new String[] {START, END}) {
                if (other.get(end).startsWith(old + "-")) {
                    other.attributes.put(end, id + other.get(end).substring(old.length()));
                }
            }
        }
        Part part = new Part(type, linked.size(), line);
        linked.put(label, part);
        return part;
    }

    /**
     * Connects a pin of the bridge with a pin of the circuit. If the pin has a wire already, a node
     * is put on it.
     */
    private void attach(final String bridgePin, final String pin) {
        String net = "MLL_" + bridgePin.replace("PORT", "");
        nets.put(bridgePin, net);
        Line wire = items().stream().filter(line -> CONNECTOR.equals(line.get(TYPE)))
                .filter(line -> pin.equals(line.get(START)) || pin.equals(line.get(END))).findFirst().orElse(null);
        if (wire == null) {
            int[] at = position(pin);
            boolean right = at[2] > 0;
            int x = at[0] + (right ? 4 : -4) * GRID;
            connect(pin, addTunnel(net, x, at[1], right), at[0], at[1], x, at[1]);
            return;
        }
        List<Integer> points = points(wire);
        int split = longestSegment(points);
        int x = middle(points.get(split), points.get(split + 2));
        int y = middle(points.get(split + 1), points.get(split + 3));
        String node = "Node-" + nextId++;
        addLine("<item itemtype=\"Node\" CircId=\"%s\" mainComp=\"false\" Pos=\"%d,%d\" />", node, x, y);
        List<Integer> second = new ArrayList<>(List.of(x, y));
        second.addAll(points.subList(split + 2, points.size()));
        List<Integer> first = new ArrayList<>(points.subList(0, split + 2));
        first.addAll(List.of(x, y));
        String end = wire.get(END);
        wire.attributes.put(END, node + "-0");
        wire.attributes.put(POINTS, join(first));
        connect(node + "-1", end, second.stream().mapToInt(Integer::intValue).toArray());
        connect(node + "-2", addTunnel(net, x + GRID, y + GRID, true), x, y, x, y + GRID, x + GRID, y + GRID);
    }

    private static int middle(final int a, final int b) {
        return a == b ? a : Math.floorDiv(a + b, 2 * GRID) * GRID;
    }

    private static String join(final List<Integer> points) {
        return points.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    private static List<Integer> points(final Line wire) {
        List<Integer> points = Stream.of(wire.get(POINTS).split(",")).filter(text -> text.matches("-?\\d+(\\.\\d+)?"))
                .map(text -> (int) Double.parseDouble(text)).collect(Collectors.toCollection(ArrayList::new));
        while (points.size() < 4 || points.size() % 2 != 0) {
            points.add(points.size() < 2 ? 0 : points.get(points.size() - 2));
        }
        return points;
    }

    private static int longestSegment(final List<Integer> points) {
        int best = 0;
        int length = -1;
        for (int i = 0; i + 3 < points.size(); i += 2) {
            int current = Math.abs(points.get(i + 2) - points.get(i)) + Math.abs(points.get(i + 3) - points.get(i + 1));
            if (current > length) {
                length = current;
                best = i;
            }
        }
        return best;
    }

    /**
     * Returns where a pin without a wire is and whether it is at the right side. This is only for
     * the look of the copy, because SimulIDE connects pins by their names.
     */
    private int[] position(final String pin) {
        Line part = items().stream().filter(line -> !line.get(ID).isEmpty() && pin.startsWith(line.get(ID) + "-"))
                .findFirst().orElse(boardLine);
        int[] at = point(part.get(POSITION));
        if (part == boardLine && board == Board.UNO) {
            String name = pin.substring(pin.lastIndexOf('-') + 1);
            if (name.matches("\\d+")) {
                int number = Integer.parseInt(name);
                return new int[] {at[0] + 8, at[1] + 16 + GRID * (number + (number > 7 ? 1 : 0)), 0};
            }
            int row = "RST".equals(name) ? 12 : 5 - (name.charAt(1) - '0');
            return new int[] {at[0] + 152, at[1] + 16 + GRID * row, 1};
        }
        return new int[] {at[0], at[1], 0};
    }

    private static int[] point(final String text) {
        String[] parts = text.split(",");
        try {
            return new int[] {(int) Double.parseDouble(parts[0]), (int) Double.parseDouble(parts[1])};
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
            return new int[2];
        }
    }

    private String addTunnel(final String net, final int x, final int y, final boolean right) {
        String id = "Tunnel-" + nextId++;
        addLine("<item itemtype=\"Tunnel\" CircId=\"%s\" mainComp=\"false\" Show_id=\"false\" Show_Val=\"false\" "
                + "Pos=\"%d,%d\" rotation=\"0\" hflip=\"1\" vflip=\"1\" label=\"%s\" Name=\"%s\" Rotated=\"%s\" />", id,
                x, y, id, net, right);
        return id + "-pin";
    }

    private void connect(final String start, final String end, final int... points) {
        addLine("<item itemtype=\"Connector\" uid=\"Connector-%d\" startpinid=\"%s\" endpinid=\"%s\" pointList=\"%s\" />",
                nextId++, start, end,
                java.util.Arrays.stream(points).mapToObj(String::valueOf).collect(Collectors.joining(",")));
    }

    /** SimulIDE ignores a wire if it comes before one of its parts. */
    private void addLine(final String format, final Object... values) {
        Line line = new Line(String.format(Locale.ROOT, format, values));
        int index = 0;
        while (index < lines.size() && !lines.get(index).text.contains("</circuit>")
                && (CONNECTOR.equals(line.get(TYPE)) || !CONNECTOR.equals(lines.get(index).get(TYPE)))) {
            index++;
        }
        lines.add(index, line);
    }

    // ------------------------------------------------------------------------- the copy

    /**
     * What the bridge needs to know.
     */
    static final class Link {
        final int port;
        final String token;
        final int baud;

        Link(final int port, final String token, final int baud) {
            this.port = port;
            this.token = token;
            this.baud = baud;
        }
    }

    /**
     * Writes the copy of the circuit with the bridge. The circuit can't be used any more after this.
     *
     * @param folder an empty folder.
     * @param firmware the HEX file or null to use the one of the circuit.
     * @param link how the bridge reaches MyLibreLab.
     */
    void write(final Path folder, @Nullable final File firmware, final Link link) throws IOException, BoardException {
        connectUart();
        setFirmware(folder, firmware);
        for (Line line : lines) {
            line.attributes.replaceAll((name, value) -> absolute(value));
        }
        addBridge();
        Files.write(folder.resolve(COPY), lines.stream().map(Line::toString).collect(Collectors.toList()));
        File parts = new File(file.getAbsoluteFile().getParentFile(), "data");
        if (parts.isDirectory()) {
            copy(parts.toPath(), folder.resolve("data"));
        }
        Path data = Files.createDirectories(folder.resolve("data").resolve(BRIDGE));
        Files.writeString(data.resolve(BRIDGE + ".as"),
                script().replace("@PORT@", String.valueOf(link.port)).replace("@TOKEN@", link.token)
                        .replace("@BAUD@", String.valueOf(link.baud))
                        .replace("@MEASURED@", String.valueOf(measured.size()))
                        .replace("@DRIVEN@", String.valueOf(driven.size())));
        Files.writeString(data.resolve(BRIDGE + ".mcu"), "<!DOCTYPE SimulIDE>\n\n<iou name=\"" + BRIDGE
                + "\" core=\"scripted\" script=\"" + BRIDGE + ".as\" data=\"1\">\n    <tcp name=\"Tcp\" />\n"
                + port(MEASURED_PIN, measured) + port("PORTD", driven)
                + "    <ioport name=\"PORTU\" pins=\"RXD,TXD\" />\n</iou>\n");
        Files.writeString(data.resolve(BRIDGE + ".package"), bridgePackage());
    }

    private static String port(final String name, final List<String> pins) {
        return pins.isEmpty() ? "" : "    <ioport name=\"" + name + "\" pins=\"" + pins.size() + "\" />\n";
    }

    private static String script() throws IOException {
        try (InputStream stream = SimulideCircuit.class.getResourceAsStream("simulide-bridge.as.txt")) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private void addBridge() {
        int left = Integer.MAX_VALUE;
        int bottom = Integer.MIN_VALUE;
        for (Line line : items()) {
            if (line.attributes.containsKey(POSITION)) {
                left = Math.min(left, point(line.get(POSITION))[0]);
                bottom = Math.max(bottom, point(line.get(POSITION))[1]);
            }
        }
        int x = Math.floorDiv(left, GRID) * GRID;
        int y = Math.floorDiv(bottom, GRID) * GRID + 10 * GRID;
        if (point(boardLine.get(POSITION))[1] + 220 > y) {
            y += 20 * GRID;
        }
        addLine("<item itemtype=\"MCU\" CircId=\"%s\" mainComp=\"false\" Show_id=\"true\" Show_Val=\"false\" "
                + "Pos=\"%d,%d\" rotation=\"0\" hflip=\"1\" vflip=\"1\" label=\"MyLibreLab\" idLabPos=\"0,-20\" "
                + "labelrot=\"0\" valLabPos=\"0,0\" valLabRot=\"0\" Links=\"%s\" />", BRIDGE_ID, x, y,
                linked.values().stream().map(part -> part.get(ID)).collect(Collectors.joining(",")));
        int row = 1;
        for (Map.Entry<String, String> net : nets.entrySet()) {
            int height = y + GRID * row++;
            connect(BRIDGE_ID + "-" + net.getKey(), addTunnel(net.getValue(), x - 3 * GRID, height, false), x - GRID,
                    height, x - 3 * GRID, height);
        }
    }

    private String bridgePackage() {
        StringBuilder text = new StringBuilder("<!DOCTYPE SimulIDE>\n\n");
        text.append("<packageB name=\"Package\" width=\"10\" height=\"").append(nets.size() + 1)
                .append("\" background=\"\" type=\"None\" >\n");
        int row = 1;
        for (String pin : nets.keySet()) {
            String id = pin.startsWith("PORTU") ? pin.substring("PORTU".length()) : pin;
            text.append(String.format(Locale.ROOT,
                    "<pin type=\"\" xpos=\"-8\" ypos=\"%d\" angle=\"180\" length=\"8\" id=\"%s\" label=\"%s\" />%n",
                    GRID * row++, id, id));
        }
        return text.append("</packageB>\n").toString();
    }

    private String absolute(final String value) {
        if (value.isBlank() || !value.contains(".") || new File(value).isAbsolute()) {
            return value;
        }
        File other = new File(file.getAbsoluteFile().getParentFile(), value);
        return other.isFile() ? other.getPath().replace(File.separatorChar, '/') : value;
    }

    private void setFirmware(final Path folder, @Nullable final File firmware) throws IOException, BoardException {
        Line main = mainProperties();
        if (main == null) {
            throw new BoardException(BoardException.SIMULATOR,
                    file.getName() + " doesn't contain the settings of the " + board.title
                            + ". Open the circuit in SimulIDE and save it again.");
        }
        File used = firmware;
        if (used == null) {
            if (main.get(PROGRAM).isBlank()) {
                throw new BoardException(BoardException.SIMULATOR,
                        "The board in " + file.getName() + " has no firmware. Choose one in the element.");
            }
            used = new File(main.get(PROGRAM));
            if (!used.isAbsolute()) {
                used = new File(file.getAbsoluteFile().getParentFile(), main.get(PROGRAM));
            }
        }
        checkFirmware(used);
        Files.copy(used.toPath(), folder.resolve("firmware.hex"));
        main.attributes.put(PROGRAM, "firmware.hex");
    }

    /** SimulIDE only writes a note to its window if a firmware is damaged. */
    static void checkFirmware(final File firmware) throws BoardException {
        if (!firmware.isFile()) {
            throw new BoardException(BoardException.SIMULATOR, "The firmware " + firmware + " doesn't exist.");
        }
        List<String> records;
        try {
            records = Files.readAllLines(firmware.toPath(), StandardCharsets.ISO_8859_1);
        } catch (IOException e) {
            throw new BoardException(BoardException.SIMULATOR, "The firmware " + firmware + " can't be read.");
        }
        boolean complete = false;
        for (String item : records) {
            String text = item.trim();
            if (text.isEmpty()) {
                continue;
            }
            int sum = text.matches(":([0-9A-Fa-f]{2}){5,}") ? 0 : 1;
            for (int i = 1; sum >= 0 && i + 1 < text.length() && text.startsWith(":"); i += 2) {
                int value = Character.digit(text.charAt(i), 16) * 16 + Character.digit(text.charAt(i + 1), 16);
                sum += value;
            }
            if ((sum & 0xFF) != 0) {
                throw new BoardException(BoardException.SIMULATOR,
                        firmware.getName() + " isn't a valid HEX file. SimulIDE can't load other files such as ELF.");
            }
            complete |= text.startsWith("00000001", 1);
        }
        if (!complete) {
            throw new BoardException(BoardException.SIMULATOR, firmware.getName() + " is not a complete HEX file.");
        }
    }

    private static void copy(final Path from, final Path to) throws IOException {
        try (Stream<Path> files = Files.walk(from)) {
            for (Path source : files.collect(Collectors.toList())) {
                Path target = to.resolve(from.relativize(source).toString());
                if (Files.isDirectory(source)) {
                    Files.createDirectories(target);
                } else {
                    Files.copy(source, target);
                }
            }
        }
    }
}
