import com.github.vlsi.gradle.crlf.CrLfSpec
import com.github.vlsi.gradle.crlf.LineEndings
import java.io.File
import java.io.StringWriter
import javax.tools.ToolProvider
import org.gradle.internal.os.OperatingSystem

plugins {
    `java-library`
    application
    kotlin("jvm")
    kotlin("kapt")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

application {
    mainClass.set("com.github.mylibrelab.MyLibreLab")
}

dependencies {
    implementation(project(":mylibrelab-settings-api"))
    implementation(project(":mylibrelab-service-manager"))
    implementation(project(":mylibrelab-util"))

    implementation(platform(project(":mylibrelab-dependencies-bom")))

    implementation("com.github.weisj:darklaf-core")
    implementation("com.github.weisj:darklaf-property-loader")
    implementation("com.github.weisj:darklaf-extensions-kotlin")
    implementation("com.github.weisj:swing-extensions-visual-padding")
    implementation("com.formdev:svgSalamander")

    implementation("org.swinglabs:swing-layout")
    implementation("com.miglayout:miglayout-swing")
    implementation("org.netbeans.external:AbsoluteLayout")

    implementation("io.github.java-native:jssc")
    implementation("net.java.dev.jna:jna-platform")
    implementation("eu.hansolo:SteelSeries")

    implementation("javax.xml.bind:jaxb-api")
    runtimeOnly("com.sun.xml.bind:jaxb-core")
    runtimeOnly("com.sun.xml.bind:jaxb-impl")

    implementation("org.tinylog:tinylog-api")
    runtimeOnly("org.tinylog:tinylog-impl")

    implementation("org.json:json")
    runtimeOnly("org.openjdk.nashorn:nashorn-core")
    compileOnly("com.google.code.findbugs:jsr305")

    kapt(project(":mylibrelab-annotations"))

    testImplementation(platform("org.junit:junit-bom:5.10.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(listOf("--add-modules", "java.desktop,java.compiler"))
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    systemProperty("java.awt.headless", "true")
}

fun Jar.includeLicenses() {
    CrLfSpec(LineEndings.LF).run {
        into("META-INF") {
            filteringCharset = "UTF-8"
            textFrom("$rootDir/licenses/INTELLIJ_LICENSE.txt")
            textFrom("$rootDir/licenses/INTELLIJ_NOTICE.txt")
            textFrom("$rootDir/licenses/MIGLAYOUT_LICENSE.txt")
        }
    }
}

tasks.jar {
    includeLicenses()
}

val jlinkModules = listOf(
    "java.base",
    "java.desktop",
    "java.logging",
    "java.xml",
    "java.datatransfer",
    "java.scripting",
    "jdk.dynalink",
    "java.sql",
    "java.compiler",
    "jdk.compiler",
    "jdk.zipfs",
    "jdk.localedata",
    "jdk.unsupported"
).joinToString(",")

fun resolveToolchainJdkHome(): File {
    val launcher = javaToolchains.launcherFor(java.toolchain).get()
    return launcher.metadata.installationPath.asFile
}

fun createLaunchers(outputDir: File, os: OperatingSystem) {
    if (os.isWindows) {
        val winBat = File(outputDir, "MyLibreLab.bat")
        winBat.writeText(
            """
            @echo off
            setlocal EnableDelayedExpansion

            set "APP_HOME=%~dp0"
            if "%APP_HOME:~-1%"=="\" set "APP_HOME=%APP_HOME:~0,-1%"

            if not exist "%APP_HOME%\runtime\bin\java.exe" (
                echo Error: Java runtime not found at %APP_HOME%\runtime\bin\java.exe
                exit /b 1
            )

            "%APP_HOME%\runtime\bin\java.exe" ^
            --add-exports=java.desktop/com.sun.java.swing=ALL-UNNAMED ^
            --add-opens=java.desktop/javax.swing=ALL-UNNAMED ^
            --add-opens=java.desktop/sun.awt=ALL-UNNAMED ^
            -Ddarklaf.useBufferedRepaintManager=true ^
            -Dmylibrelab.elements="%APP_HOME%\elements" ^
            -Dmylibrelab.home="%APP_HOME%" ^
            -cp "%APP_HOME%\lib\*" com.github.mylibrelab.MyLibreLab %*
            exit /b %ERRORLEVEL%
            """.trimIndent() + "\r\n"
        )
    } else {
        val unixSh = File(outputDir, "MyLibreLab.sh")
        unixSh.writeText(
            """
            #!/usr/bin/env bash
            set -euo pipefail

            DIR="$(cd "$(dirname "${'$'}0")" && pwd)"

            if [ ! -f "${'$'}DIR/runtime/bin/java" ]; then
                echo "Error: Java runtime not found at ${'$'}DIR/runtime/bin/java" >&2
                exit 1
            fi

            exec "${'$'}DIR/runtime/bin/java" \
                --add-exports=java.desktop/com.sun.java.swing=ALL-UNNAMED \
                --add-opens=java.desktop/javax.swing=ALL-UNNAMED \
                --add-opens=java.desktop/sun.awt=ALL-UNNAMED \
                -Ddarklaf.useBufferedRepaintManager=true \
                -Dmylibrelab.elements="${'$'}DIR/elements" \
                -Dmylibrelab.home="${'$'}DIR" \
                -cp "${'$'}DIR/lib/*" com.github.mylibrelab.MyLibreLab "${'$'}@"
            """.trimIndent() + "\n"
        )
        unixSh.setExecutable(true)
        if (os.isMacOsX) {
            val macCmd = File(outputDir, "MyLibreLab.command")
            macCmd.writeText(unixSh.readText())
            macCmd.setExecutable(true)
        }
    }
}

val createCustomRuntime by tasks.registering {
    group = "distribution"
    description = "Create a minimal jlink Java 17 runtime image for MyLibreLab"

    val runtimeDir = layout.buildDirectory.dir("custom-runtime").get().asFile
    outputs.dir(runtimeDir)

    doLast {
        val os = OperatingSystem.current()
        val jdkHome = resolveToolchainJdkHome()
        val jlinkExe = File(jdkHome, "bin/jlink${if (os.isWindows) ".exe" else ""}")
        require(jlinkExe.exists()) { "jlink not found at ${jlinkExe.absolutePath}" }

        if (runtimeDir.exists()) {
            runtimeDir.deleteRecursively()
        }
        exec {
            commandLine(
                jlinkExe.absolutePath,
                "--add-modules", jlinkModules,
                "--output", runtimeDir.absolutePath,
                "--no-header-files",
                "--no-man-pages",
                "--compress=2",
                "--strip-debug"
            )
        }
    }
}

val compileElements by tasks.registering {
    group = "distribution"
    description = "Compile legacy MyOpenLab elements and hardware drivers into application/build/compiled-elements"
    dependsOn(tasks.named("installDist"))

    val srcElements = project.rootDir.resolve("elements")
    val outElements = layout.buildDirectory.dir("compiled-elements").get().asFile
    inputs.dir(srcElements)
    outputs.dir(outElements)

    doLast {
        val installLib = layout.buildDirectory.dir("install/${project.name}/lib").get().asFile
        if (outElements.exists()) {
            outElements.deleteRecursively()
        }
        copy {
            from(srcElements)
            into(outElements)
            exclude("**/Make.bat", "**/Clean.bat", "**/clear.bat", "**/compileExpression-java.bat")
        }

        val compiler = ToolProvider.getSystemJavaCompiler()
            ?: error("No system JavaCompiler available; run Gradle with a full JDK 17.")

        val baseJars = installLib.listFiles { _, name -> name.endsWith(".jar") }
            ?.map { it.absolutePath }
            ?.sorted()
            ?: emptyList()
        val baseCp = (baseJars + outElements.absolutePath).joinToString(File.pathSeparator)

        // 1. Compile shared elements/tools/*.java first
        // CustomAnalogComp_1_JV and CustomAnalogComp_2_JV redeclare package-private Beschriftung/Beschriftung2
        // so compile the core tools set first, then those two variants individually.
        val toolsDir = File(outElements, "tools")
        val allToolSources = toolsDir.listFiles { _, name -> name.endsWith(".java") }?.sorted() ?: emptyList()
        val variantNames = setOf("CustomAnalogComp_1_JV.java", "CustomAnalogComp_2_JV.java")
        val coreToolSources = allToolSources.filterNot { it.name in variantNames }
        val variantToolSources = allToolSources.filter { it.name in variantNames }
        compiler.getStandardFileManager(null, null, Charsets.ISO_8859_1).use { fm ->
            val opts = listOf(
                "-proc:none", "-nowarn", "-encoding", "ISO-8859-1",
                "-cp", baseCp,
                "-d", outElements.absolutePath
            )
            if (coreToolSources.isNotEmpty()) {
                val diag = StringWriter()
                val ok = compiler.getTask(diag, fm, null, opts, null, fm.getJavaFileObjectsFromFiles(coreToolSources)).call()
                if (!ok) {
                    logger.warn("Core elements/tools/*.java compile warnings:\n$diag")
                }
            }
            for (vf in variantToolSources) {
                val diag = StringWriter()
                val ok = compiler.getTask(diag, fm, null, opts, null, fm.getJavaFileObjectsFromFiles(listOf(vf))).call()
                if (!ok) {
                    logger.warn("Variant tool ${vf.name} compile warnings:\n$diag")
                }
            }
        }

        // 2. Compile each element & driver src/ directory into its sibling bin/ directory
        val srcDirs = outElements.walkTopDown()
            .filter { it.isDirectory && it.name.equals("src", ignoreCase = true) }
            .filter { dir -> dir.listFiles { _, n -> n.endsWith(".java") }?.isNotEmpty() == true }
            .sortedBy { it.absolutePath }
            .toList()

        var okCount = 0
        var failCount = 0
        val failedNames = mutableListOf<String>()

        compiler.getStandardFileManager(null, null, Charsets.ISO_8859_1).use { fm ->
            for (srcDir in srcDirs) {
                val javaFiles = srcDir.listFiles { _, n -> n.endsWith(".java") }?.sorted() ?: continue
                val binDir = File(srcDir.parentFile, "bin").apply { mkdirs() }
                val cp = listOf(baseCp, srcDir.absolutePath, binDir.absolutePath).joinToString(File.pathSeparator)
                val opts = listOf(
                    "-proc:none", "-nowarn", "-encoding", "ISO-8859-1",
                    "-cp", cp,
                    "-d", binDir.absolutePath
                )
                val diag = StringWriter()
                val units = fm.getJavaFileObjectsFromFiles(javaFiles)
                val ok = compiler.getTask(diag, fm, null, opts, null, units).call()
                if (ok) {
                    okCount++
                } else {
                    failCount++
                    failedNames.add(srcDir.parentFile.relativeTo(outElements).path)
                }
            }
        }

        val classCount = outElements.walkTopDown().count { it.isFile && it.extension == "class" }
        println("compileElements: $okCount/${srcDirs.size} element/driver dirs compiled ($classCount .class files); $failCount legacy dirs skipped")
        if (failedNames.isNotEmpty()) {
            println("Skipped legacy dirs (first 20): ${failedNames.take(20).joinToString(", ")}")
        }
        require(classCount > 0) { "compileElements produced 0 .class files!" }
    }
}

val createPortableApp by tasks.registering {
    group = "distribution"
    description = "Create a relocatable portable app directory with custom JRE and elements"
    dependsOn(tasks.named("installDist"), createCustomRuntime, compileElements)

    doLast {
        val os = OperatingSystem.current()
        val installDir = layout.buildDirectory.dir("install/${project.name}").get().asFile
        val runtimeSrc = layout.buildDirectory.dir("custom-runtime").get().asFile
        val outputDir = layout.buildDirectory.dir("portable").get().asFile

        if (outputDir.exists()) {
            outputDir.deleteRecursively()
        }
        outputDir.mkdirs()

        copy {
            from(File(installDir, "lib"))
            into(File(outputDir, "lib"))
        }
        copy {
            from(runtimeSrc)
            into(File(outputDir, "runtime"))
        }

        val compiledElements = layout.buildDirectory.dir("compiled-elements").get().asFile
        val elementsSrc = if (compiledElements.exists()) compiledElements else project.rootDir.resolve("elements")
        if (elementsSrc.exists()) {
            copy {
                from(elementsSrc)
                into(File(outputDir, "elements"))
            }
        } else {
            File(outputDir, "elements").mkdirs()
        }

        createLaunchers(outputDir, os)
        println("Portable app created at: ${outputDir.absolutePath}")
    }
}

val createAppImage by tasks.registering {
    group = "distribution"
    description = "Create a native jpackage app-image with bundled Java 17 runtime and elements"
    dependsOn(tasks.named("installDist"), createCustomRuntime, compileElements)

    doLast {
        val os = OperatingSystem.current()
        val jdkHome = resolveToolchainJdkHome()
        val jpackageExe = File(jdkHome, "bin/jpackage${if (os.isWindows) ".exe" else ""}")
        require(jpackageExe.exists()) { "jpackage not found at ${jpackageExe.absolutePath}" }

        val installLib = layout.buildDirectory.dir("install/${project.name}/lib").get().asFile
        val runtimeDir = layout.buildDirectory.dir("custom-runtime").get().asFile
        val destDir = layout.buildDirectory.dir("jpackage").get().asFile
        val mainJarName = tasks.named<Jar>("jar").get().archiveFileName.get()
        // jpackage requires a numeric version with at most 3 parts on macOS (major.minor.patch)
        val rawVersion = project.version.toString()
        val appVersion = if (os.isMacOsX) {
            rawVersion.split(".").take(3).joinToString(".")
        } else {
            rawVersion
        }

        if (destDir.exists()) {
            destDir.deleteRecursively()
        }
        destDir.mkdirs()

        val iconFile = when {
            os.isWindows -> project.rootDir.resolve("packaging/windows/app.ico")
            os.isMacOsX -> project.rootDir.resolve("packaging/macos/app.icns")
            else -> project.rootDir.resolve("packaging/linux/app.png")
        }

        val cmd = mutableListOf(
            jpackageExe.absolutePath,
            "--type", "app-image",
            "--name", "MyLibreLab",
            "--app-version", appVersion,
            "--vendor", "MyLibreLab",
            "--description", "MyLibreLab visual programming environment",
            "--input", installLib.absolutePath,
            "--main-jar", mainJarName,
            "--main-class", "com.github.mylibrelab.MyLibreLab",
            "--runtime-image", runtimeDir.absolutePath,
            "--dest", destDir.absolutePath,
            "--java-options", "--add-exports=java.desktop/com.sun.java.swing=ALL-UNNAMED",
            "--java-options", "--add-opens=java.desktop/javax.swing=ALL-UNNAMED",
            "--java-options", "--add-opens=java.desktop/sun.awt=ALL-UNNAMED",
            "--java-options", "-Ddarklaf.useBufferedRepaintManager=true",
            "--java-options", "-Dmylibrelab.elements=\$APPDIR/elements",
            "--java-options", "-Dmylibrelab.home=\$APPDIR"
        )
        if (iconFile.exists()) {
            cmd.addAll(listOf("--icon", iconFile.absolutePath))
        }

        exec {
            commandLine(cmd)
        }

        // Copy elements into the jpackage app directory ($APPDIR/elements)
        val appDir = when {
            os.isWindows -> File(destDir, "MyLibreLab/app")
            os.isMacOsX -> File(destDir, "MyLibreLab.app/Contents/app")
            else -> File(destDir, "MyLibreLab/lib/app")
        }
        require(appDir.exists()) { "Expected jpackage app dir not found at ${appDir.absolutePath}" }

        val compiledElements = layout.buildDirectory.dir("compiled-elements").get().asFile
        val elementsSrc = if (compiledElements.exists()) compiledElements else project.rootDir.resolve("elements")
        if (elementsSrc.exists()) {
            copy {
                from(elementsSrc)
                into(File(appDir, "elements"))
            }
        }
        println("Native jpackage app-image created at: ${destDir.absolutePath}")
    }
}

val createMonolith by tasks.registering {
    group = "distribution"
    description = "Create a single-file monolithic portable native executable embedding the JRE, app JARs, and compiled elements"
    dependsOn(createPortableApp)

    doLast {
        val os = OperatingSystem.current()
        val archRaw = System.getProperty("os.arch") ?: ""
        val isArm64 = archRaw.contains("aarch64", ignoreCase = true) || archRaw.contains("arm64", ignoreCase = true)
        val (osTag, archTag, ext) = when {
            os.isWindows -> Triple("windows", if (isArm64) "arm64" else "x64", ".exe")
            os.isMacOsX -> Triple("macos", if (isArm64) "arm64" else "x64", "")
            else -> Triple("linux", if (isArm64) "aarch64" else "x86_64", "")
        }

        val portableDir = layout.buildDirectory.dir("portable").get().asFile
        val srcDir = layout.buildDirectory.dir("monolith-src").get().asFile
        val outDir = layout.buildDirectory.dir("monolith").get().asFile
        if (srcDir.exists()) srcDir.deleteRecursively()
        outDir.mkdirs()

        copy {
            from(project.rootDir.resolve("packaging/monolith"))
            into(srcDir)
        }

        val packArgs = mutableListOf(
            "go", "run", "./cmd/pack",
            "-src", portableDir.absolutePath,
            "-out", File(srcDir, "payload.tar.gz").absolutePath,
            "-sha", File(srcDir, "payload.sha256").absolutePath
        )
        if (os.isMacOsX) {
            val icns = project.rootDir.resolve("packaging/macos/app.icns")
            if (icns.exists()) {
                packArgs.addAll(listOf("-icns", icns.absolutePath))
            }
        }
        exec {
            workingDir = srcDir
            commandLine(packArgs)
        }

        val ver = project.version.toString()
        val outBin = File(outDir, "MyLibreLab-$ver-$osTag-$archTag$ext")
        val ldflags = buildString {
            append("-s -w -X main.appVersion=$ver")
            if (os.isWindows) {
                append(" -H=windowsgui")
            }
        }
        val (goOs, goArch) = when {
            os.isWindows -> "windows" to if (archTag == "arm64") "arm64" else "amd64"
            os.isMacOsX -> "darwin" to if (archTag == "arm64") "arm64" else "amd64"
            else -> "linux" to if (archTag == "aarch64") "arm64" else "amd64"
        }
        exec {
            workingDir = srcDir
            environment("CGO_ENABLED", "0")
            environment("GOOS", goOs)
            environment("GOARCH", goArch)
            commandLine("go", "build", "-trimpath", "-ldflags=$ldflags", "-o", outBin.absolutePath, ".")
        }

        if (os.isMacOsX) {
            exec {
                commandLine("codesign", "--force", "--sign", "-", outBin.absolutePath)
            }
        }

        exec {
            commandLine(outBin.absolutePath, "--verify")
        }
        println("Monolithic portable binary created & verified: ${outBin.absolutePath} (${outBin.length() / (1024 * 1024)} MB)")
    }
}
