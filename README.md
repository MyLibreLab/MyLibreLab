# MyLibreLab

[![CI](https://github.com/MyLibreLab/MyLibreLab/actions/workflows/ci.yml/badge.svg)](https://github.com/MyLibreLab/MyLibreLab/actions/workflows/ci.yml)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](https://www.gnu.org/licenses/gpl-3.0)

MyLibreLab is a cross-platform, pure-English FLOSS fork of [MyOpenLab](https://myopenlab.org/) for visual electronics, control, and hardware programming. It preserves legacy MyOpenLab hardware support while modernizing the Java 17 runtime, cross-architecture serial I/O (`io.github.java-native:jssc`), and self-contained portable packaging.

## Releases & Supported Platforms

Pre-built self-contained bundles (with a bundled Java 17 runtime — no external Java installation required) are published on [GitHub Releases](https://github.com/MyLibreLab/MyLibreLab/releases):

| OS | Architecture | Portable Distribution | Native Package |
|---|---|---|---|
| **Linux** | `x86_64`, `aarch64` | Single-file `.AppImage`, `.tar.gz` | `.deb`, `.rpm` |
| **macOS** | `arm64` (Apple Silicon), `x64` (Intel) | `.dmg` (`MyLibreLab.app`), `.tar.gz` | `.dmg` |
| **Windows** | `x64`, `arm64` | `-portable.zip` (`MyLibreLab.exe`) | `.msi` |

All release artifacts are accompanied by `SHA256SUMS.txt`.

## Building from Source

### Prerequisites
- **JDK 17** (Eclipse Temurin / OpenJDK 17)
- **Git**

### Common Gradle Commands

```bash
# Run unit tests, Autostyle checks, and SonarLint
./gradlew check

# Run the application directly
./gradlew :mylibrelab-application:run

# Build a native jpackage app-image (bundled JRE + compiled elements)
./gradlew :mylibrelab-application:createAppImage

# Build a relocatable portable directory bundle
./gradlew :mylibrelab-application:createPortableApp
```

On Windows, use `gradlew.bat` instead of `./gradlew`.

## Project Structure

```text
MyLibreLab/
├── annotations/        # Compile-time @Service / @Provider annotation processors
├── application/        # Main Swing/Kotlin application and VisualLogic engine
├── dependencies-bom/   # Centralized dependency versions
├── elements/           # Circuit elements, front-panel elements, and hardware drivers
├── packaging/          # Native icons (ICO, ICNS, PNG, SVG)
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
