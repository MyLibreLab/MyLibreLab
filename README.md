# MyLibreLab

[![CI](https://github.com/MyLibreLab/MyLibreLab/actions/workflows/ci.yml/badge.svg)](https://github.com/MyLibreLab/MyLibreLab/actions/workflows/ci.yml)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](https://www.gnu.org/licenses/gpl-3.0)

MyLibreLab is a hardware/vendor-agnostic, cross-platform, pure-English FLOSS fork of [MyOpenLab](https://myopenlab.org/) for visual electronics, control, and hardware programming. It preserves legacy MyOpenLab hardware support while modernizing the Java 17 runtime, cross-architecture serial I/O (`io.github.java-native:jssc`), and single-file monolithic portable packaging.

## Releases & Monolithic Portable Binaries

Every release on [GitHub Releases](https://github.com/MyLibreLab/MyLibreLab/releases) publishes **single-file monolithic portable executable binaries** (no installers, no archives, no external Java installation, no FUSE dependency). Each executable embeds its own Java 17 runtime, all application libraries, compiled elements, and legacy hardware drivers:

| OS | Architecture | Single-File Monolithic Executable |
|---|---|---|
| **Windows** | `x64` (`amd64`) | `MyLibreLab-<version>-windows-x64.exe` |
| **Windows** | `arm64` | `MyLibreLab-<version>-windows-arm64.exe` |
| **Linux** | `x86_64` | `MyLibreLab-<version>-linux-x86_64` |
| **Linux** | `aarch64` (`arm64`) | `MyLibreLab-<version>-linux-aarch64` |
| **macOS** | `arm64` (Apple Silicon) | `MyLibreLab-<version>-macos-arm64` |
| **macOS** | `x64` (Intel) | `MyLibreLab-<version>-macos-x64` |

All release binaries are accompanied by `SHA256SUMS.txt` and support built-in self-verification:

```bash
# On Linux / macOS:
chmod +x MyLibreLab-*-linux-x86_64
./MyLibreLab-*-linux-x86_64 --verify
./MyLibreLab-*-linux-x86_64
```

Place an empty `.portable` file next to the binary (or set `MYLIBRELAB_CACHE_DIR`) to keep its extracted runtime cache strictly beside the executable (e.g., on a USB drive).

## Building from Source

### Prerequisites
- **JDK 17** (Eclipse Temurin / Microsoft OpenJDK 17)
- **Go 1.21+** (for `createMonolith` single-file packaging)
- **Git**

### Common Gradle Commands

```bash
# Run unit tests, Autostyle checks, and SonarLint
./gradlew check

# Build & self-verify the single-file monolithic portable binary for the host OS/arch
./gradlew :mylibrelab-application:createMonolith

# Run the application directly
./gradlew :mylibrelab-application:run
```

On Windows, use `gradlew.bat` instead of `./gradlew`. The macOS binaries can also be built on Linux, see [packaging/macos](packaging/macos/README.md).

See [Boards](docs/boards.md) to control or program a microcontroller board, real or simulated, and [Mechanisms](docs/mechanisms.md) to control a machine designed in FreeCAD before it is built. See the [setup guide](docs/setup-guide.md) for the IDE setup, serial ports and other hardware, and how to develop elements.

## Project Structure

```text
MyLibreLab/
├── annotations/        # Compile-time @Service / @Provider annotation processors
├── application/        # Main Swing/Kotlin application and VisualLogic engine
├── dependencies-bom/   # Centralized dependency versions
├── elements/           # Circuit elements, front-panel elements, and hardware drivers
├── packaging/          # Native icons (ICO, ICNS, PNG, SVG) and Go monolithic bundler
├── service-manager/    # ServiceLoader-based service & provider registry
├── settings-api/       # Persistent settings framework
└── util/               # Shared utilities and i18n/text abstractions
```

## Contributing & Security

- See [CONTRIBUTING.md](CONTRIBUTING.md), [docs/code-guidlines.md](docs/code-guidlines.md), and [docs/software-quality-standards.md](docs/software-quality-standards.md).
- For security issues, see [SECURITY.md](SECURITY.md).

## License

Licensed under the **GNU General Public License v3.0** — see [LICENSE](LICENSE).
Based on MyOpenLab by Carmelo Salafia (www.myopenlab.de).
