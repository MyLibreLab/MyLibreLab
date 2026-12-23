# macOS files without a Mac

The release files `MyLibreLab-<version>-macos-arm64` and `-macos-x64` are built on Linux, because GitHub often has no Mac for a job. Requirements: Linux on `x86_64`, JDK 17, Go and Python 3.12.

```bash
./gradlew :mylibrelab-application:createMonolith -PmonolithTarget=macos-arm64
./gradlew :mylibrelab-application:createMonolith -PmonolithTarget=macos-x64
```

The files are in `application/build/monolith`. On a Mac, `createMonolith` without `-PmonolithTarget` builds the file for this Mac with the tools of Apple, as before.

## How it works

| Part | How it is created |
|---|---|
| Java runtime | `jlink` of the Linux JDK with the modules (`jmods`) of the macOS JDK. Both have the same version. |
| Application and elements | The same as for the other systems. The JARs contain the native libraries for macOS. |
| Launcher | Go creates programs for macOS on each system. |
| Signature of the launcher | `rcodesign` instead of `codesign`. Both create an ad-hoc signature, no Apple account is needed. The native files of the JDK and in the JARs keep the signatures of their authors. |

There is no application bundle (`.app`), so `jpackage` is not needed. The task `createAppImage` still needs a Mac for macOS.

`bootstrap.py` downloads the JDKs and `rcodesign` into `build/macos-tools` and checks their SHA-256.

**Before each release** compare the JDK in [toolchain.toml](toolchain.toml) with the newest Java 17 of Eclipse Temurin. The macOS files get exactly this version. The build shows a warning if the build machine has another one.

## What is checked

1. `verify_monolith.py` reads the finished file on Linux: processor, signatures, linked libraries, SHA-256 of the payload, Java runtime, application, elements and native libraries. It can not start the file.
2. `acceptance_macos.sh` starts the finished file on a real Mac: `codesign --verify`, `--version`, `--verify` and the Java runtime. It opens no window. In the release workflow this is the job *Start on a Mac*.

The release waits at most 20 minutes for the second check. A failed check stops the release. Without a Mac the release is published, the workflow shows a warning, and the release notes say `NOT TESTED on a Mac`. In this case start the file on a Mac, or run the job again later, and then correct the line in the release notes:

```bash
bash packaging/macos/acceptance_macos.sh MyLibreLab-<version>-macos-arm64 arm64
bash packaging/macos/acceptance_macos.sh MyLibreLab-<version>-macos-x64 x86_64
```

`bootstrap.py`, `macho.py`, `verify_monolith.py` and `acceptance_macos.sh` are based on [floss-macos-gui-mwe](https://github.com/Foadsf/floss-macos-gui-mwe) (MIT License).
