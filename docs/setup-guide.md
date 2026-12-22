# Setup guide

- [Using MyLibreLab](#using-mylibrelab)
- [Accessing hardware](#accessing-hardware)
- [Developing MyLibreLab](#developing-mylibrelab)
- [Developing elements](#developing-elements)
- [Troubleshooting](#troubleshooting)

## Using MyLibreLab

Download the file for your platform from the [releases page](https://github.com/MyLibreLab/MyLibreLab/releases) and run it. It contains its own Java runtime, nothing else has to be installed.

- **Windows:** run the `.exe` file.
- **Linux:** `chmod +x MyLibreLab-*-linux-*`, then run the file.
- **macOS:** `chmod +x MyLibreLab-*-macos-*`, then run the file from a terminal. The binaries are not notarized by Apple. If macOS refuses to run a file which you downloaded from the releases page, allow it under *System Settings > Privacy & Security*.

Settings, the list of projects and the log files (`logs`) are stored in the directory `VisualLogic` in your home directory. Your own elements are in `MyLibreLab/UserElements` in your home directory, *Options* can change this. How the user interface is arranged is described in the [guidelines](ui-guidelines.md#what-has-moved).

### Keyboard shortcuts

`Ctrl` is the `Command` key on macOS.

| Action | Shortcut |
|---|---|
| New project / open project / open VM | `Ctrl+N` / `Ctrl+O` / `Ctrl+Shift+O` |
| Save / save as / print | `Ctrl+S` / `Ctrl+Shift+S` / `Ctrl+P` |
| Undo / redo | `Ctrl+Z` / `Ctrl+Y` |
| Cut / copy / paste / select all | `Ctrl+X` / `Ctrl+C` / `Ctrl+V` / `Ctrl+A` |
| Search and insert an element | `Ctrl+Space` in a panel |
| Cancel inserting or connecting | `Esc` |
| Add a branch to a wire | `Ctrl` + click the wire |
| Start / stop | `F5` / `Shift+F5` |
| Pause / step / resume | `F6` / `F7` / `F8` |

## Accessing hardware

### Serial ports (Arduino, Firmata, RS232)

Serial ports are accessed using [jSSC](https://github.com/java-native/jssc), which contains the native libraries for all supported platforms. **RXTX is not used any more and must not be installed.**

- **Windows:** the board has to appear as `COMx` in the device manager. Boards with a CH340, CP210x or FTDI chip may need the driver of the chip manufacturer.
- **Linux:** your user needs access to the port. Add it to the group which owns the device, then log out and in again:

  ```bash
  ls -l /dev/ttyUSB0 /dev/ttyACM0   # shows the group, usually dialout (Debian, Ubuntu, Fedora) or uucp (Arch)
  sudo usermod -aG dialout "$USER"
  ```

- **macOS:** use the `/dev/cu.*` port, not the `/dev/tty.*` port.

A port can only be used by one program at a time. Close the serial monitor of the Arduino IDE before starting a VM.

For the Firmata elements upload the example *File > Examples > Firmata > StandardFirmata* of the Arduino IDE to the board first.

### Raspberry Pi

The elements in *Interface > Raspberry* use Pi4J 1.x, which is based on the discontinued WiringPi library. It does not know recent boards.

### USB interface boards

The elements for the Velleman K8047 and K8055 and the CompuLAB-USB board call the library (`.dll`) of the manufacturer. It is only available for Windows, is not distributed with MyLibreLab and has to be on the `PATH`.

## Developing MyLibreLab

### Requirements

- **JDK 17**, for example [Eclipse Temurin](https://adoptium.net/temurin/releases/?version=17). `JAVA_HOME` has to point to it. A newer JDK up to version 24 works as well, Gradle 8.14 does not run with Java 25. MyLibreLab itself is always compiled with a JDK 17. Gradle uses an installed one or downloads it.
- **Git**
- **Go 1.21** or newer, only for the single file executable (`createMonolith`)

Gradle itself is downloaded by the wrapper.

### Command line

On Windows use `gradlew.bat` instead of `./gradlew`.

```bash
git clone https://github.com/MyLibreLab/MyLibreLab.git
cd MyLibreLab
./gradlew :mylibrelab-application:compileElements   # compile the elements and drivers, takes a few minutes the first time
./gradlew run                                       # start the application
./gradlew check                                     # tests, code style and static analysis
./gradlew autostyleApply                            # fix the code style
```

### IDE

The project is a plain Gradle project and does not depend on an IDE. The user interface is written in Java code, there are no files of a GUI builder.

- **IntelliJ IDEA:** *File > Open* and select the root directory. Choose the JDK 17 (or up to 24) as *Gradle JVM* in *Settings > Build, Execution, Deployment > Build Tools > Gradle*.
- **Eclipse:** *File > Import > Gradle > Existing Gradle Project*. Choose the JDK 17 (or up to 24) in the import options.
- **NetBeans:** *File > Open Project* and select the root directory.
- **VS Code:** install the *Extension Pack for Java* and open the root directory.

Run the Gradle task `run` instead of the main class. It passes the JVM options which are required by the look and feel.

### Packages

New code belongs into a package below `com.github.mylibrelab`. The other packages (`VisualLogic`, `BasisStatus`, `Peditor`, ...) are inherited from MyOpenLab. Classes of these packages are referenced by name in the sources of all elements, including the ones users have written themselves, and in saved files. They must not be moved or renamed. A test makes sure that no new classes are added to them.

## Developing elements

An element is a directory below `elements/CircuitElements` or `elements/FrontElements`:

```text
MyElement/
├── definition.def   # caption, class names, icon and further class path entries
├── src/             # Java sources and images
└── bin/             # images and libraries used at run time, the classes are compiled into this directory
```

- `./gradlew :mylibrelab-application:compileElements` compiles all elements into `application/build/compiled-elements`. The build fails if an element does not compile.
- `ClassPath` in `definition.def` is only needed for libraries which are not part of MyLibreLab. Missing entries are ignored.
- `REDIRECT` in `definition.def` refers to another element. Use it if an element is moved, so that existing files still open.
- If an element can not be compiled because a library is not available, it can be listed with the reason in `elements/unsupported.txt`. At the moment all elements compile.

## Troubleshooting

| Problem | Solution |
|---|---|
| `Java xx can not build MyLibreLab` | Install a JDK from 17 to 24 and set `JAVA_HOME`. |
| An element is shown as missing | Look for the name of the element in the log file. If you run from the sources, run the task `compileElements` first. |
| There is no serial port in the list | See [Serial ports](#serial-ports-arduino-firmata-rs232). |
| Anything else | [Open an issue](https://github.com/MyLibreLab/MyLibreLab/issues) and attach the log file from `VisualLogic/logs`. |
