import com.github.vlsi.gradle.crlf.CrLfSpec
import com.github.vlsi.gradle.crlf.LineEndings
import groovy.json.JsonSlurper
import java.io.File
import java.io.StringWriter
import java.util.TreeMap
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.tools.StandardJavaFileManager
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
    // The same options as in the launchers of the distributions below.
    applicationDefaultJvmArgs = listOf(
        "--add-exports=java.desktop/com.sun.java.swing=ALL-UNNAMED",
        "--add-opens=java.desktop/javax.swing=ALL-UNNAMED",
        "--add-opens=java.desktop/sun.awt=ALL-UNNAMED"
    )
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
    // Used by the Raspberry Pi elements.
    runtimeOnly("com.pi4j:pi4j-core")

    // Used by elements only: 3D robots, webcam and fuzzy control.
    runtimeOnly("org.jogamp.java3d:java3d-core")
    runtimeOnly("org.jogamp.java3d:java3d-utils")
    for (platform in listOf("windows-amd64", "linux-amd64", "linux-aarch64", "macosx-universal")) {
        runtimeOnly("org.jogamp.gluegen:gluegen-rt::natives-$platform")
        runtimeOnly("org.jogamp.jogl:jogl-all::natives-$platform")
    }
    runtimeOnly("com.github.sarxos:webcam-capture")
    runtimeOnly("org.tinylog:slf4j-tinylog")
    runtimeOnly("antlr:antlr")
    runtimeOnly("org.jfree:jfreechart")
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

interface ExecOperationsProvider {
    @get:Inject
    val execOperations: ExecOperations
}

val execOperations = objects.newInstance<ExecOperationsProvider>().execOperations

fun resolveToolchainJdkHome(): File {
    val launcher = javaToolchains.launcherFor(java.toolchain).get()
    return launcher.metadata.installationPath.asFile
}

/**
 * Creates the single file for macOS on Linux: -PmonolithTarget=macos-arm64 or macos-x64. Without it all tasks build for
 * the system they run on. See packaging/macos/README.md.
 */
val macosTarget: String? = providers.gradleProperty("monolithTarget").orNull?.also {
    require(it == "macos-arm64" || it == "macos-x64") { "monolithTarget must be macos-arm64 or macos-x64, not $it" }
}
val targetOs: OperatingSystem = if (macosTarget != null) OperatingSystem.MAC_OS else OperatingSystem.current()
val macosTools: File = project.rootDir.resolve("build/macos-tools")

/** A value of the file which packaging/macos/bootstrap.py writes: jlink, jmods, rcodesign or jdkVersion. */
fun macosTool(name: String): String =
    (JsonSlurper().parse(File(macosTools, "tools.json")) as Map<*, *>)[name] as String

val bootstrapMacosTools = tasks.register<Exec>("bootstrapMacosTools") {
    group = "distribution"
    description = "Download the pinned tools which create the macOS files on Linux (needs -PmonolithTarget)"
    val target = macosTarget
    doFirst {
        requireNotNull(target) { "Set -PmonolithTarget=macos-arm64 or macos-x64" }
    }
    commandLine(
        "python3", project.rootDir.resolve("packaging/macos/bootstrap.py").absolutePath,
        target.orEmpty(), macosTools.absolutePath
    )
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

val createCustomRuntime = tasks.register("createCustomRuntime") {
    group = "distribution"
    description = "Create a minimal jlink Java 17 runtime image for MyLibreLab"

    val runtimeDir = layout.buildDirectory.dir("custom-runtime").get().asFile
    outputs.dir(runtimeDir)
    inputs.property("target", macosTarget.orEmpty())
    if (macosTarget != null) {
        dependsOn(bootstrapMacosTools)
        inputs.file(project.rootDir.resolve("packaging/macos/toolchain.toml"))
    }

    doLast {
        if (macosTarget != null) {
            val version = macosTool("jdkVersion")
            val hostVersion = javaToolchains.launcherFor(java.toolchain).get().metadata.javaRuntimeVersion
            if (!hostVersion.startsWith(version)) {
                // GitHub shows this form at the top of the workflow run.
                println("::warning::The macOS file gets Java $version, but this machine has $hostVersion. Update packaging/macos/toolchain.toml.")
            }
            runtimeDir.deleteRecursively()
            execOperations.exec {
                commandLine(
                    macosTool("jlink"),
                    "--module-path", macosTool("jmods"),
                    "--add-modules", jlinkModules,
                    "--output", runtimeDir.absolutePath,
                    "--no-header-files",
                    "--no-man-pages",
                    "--compress=2",
                    // --strip-debug also starts objcopy of Linux, which can not read the files for macOS.
                    "--strip-java-debug-attributes"
                )
            }
            return@doLast
        }

        val os = OperatingSystem.current()
        val jdkHome = resolveToolchainJdkHome()
        val jlinkExe = File(jdkHome, "bin/jlink${if (os.isWindows) ".exe" else ""}")
        require(jlinkExe.exists()) { "jlink not found at ${jlinkExe.absolutePath}" }

        if (runtimeDir.exists()) {
            runtimeDir.deleteRecursively()
        }
        execOperations.exec {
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

val compileElements = tasks.register("compileElements") {
    group = "distribution"
    description = "Compile the elements and hardware drivers into application/build/compiled-elements"

    val srcElements = project.rootDir.resolve("elements")
    val outElements = layout.buildDirectory.dir("compiled-elements").get().asFile
    // Elements are compiled against the application and everything it ships with.
    val elementsClasspath = files(tasks.jar, configurations.runtimeClasspath)
    inputs.dir(srcElements).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.files(elementsClasspath).withNormalizer(ClasspathNormalizer::class)
    outputs.dir(outElements)

    doLast {
        if (outElements.exists()) {
            outElements.deleteRecursively()
        }
        copy {
            from(srcElements)
            into(outElements)
            exclude("**/Make.bat", "**/Clean.bat", "**/clear.bat", "**/compileExpression-java.bat")
        }

        val compiler = ToolProvider.getSystemJavaCompiler()
            ?: error("No system JavaCompiler available; run Gradle with a full JDK 17 or newer.")
        // Gradle may run with a newer JDK than the Java 17 runtime which loads the elements.
        val javaRelease = java.toolchain.languageVersion.get().toString()
        val baseCp = (elementsClasspath.files + outElements).joinToString(File.pathSeparator)

        // A file manager isn't thread safe but expensive to create, because it indexes all jars.
        val fileManagers = ConcurrentLinkedQueue<StandardJavaFileManager>()
        val fileManager = ThreadLocal.withInitial {
            compiler.getStandardFileManager(null, null, Charsets.ISO_8859_1).also { fileManagers.add(it) }
        }

        fun compile(sources: List<File>, outDir: File, extraCp: List<File> = emptyList()): String? {
            val diagnostics = StringWriter()
            val options = listOf(
                "-proc:none", "-nowarn", "-encoding", "ISO-8859-1",
                "--release", javaRelease,
                "-cp", (listOf(baseCp) + extraCp).joinToString(File.pathSeparator),
                "-d", outDir.absolutePath
            )
            val fm = fileManager.get()
            val units = fm.getJavaFileObjectsFromFiles(sources)
            val ok = compiler.getTask(diagnostics, fm, null, options, null, units).call()
            return if (ok) null else diagnostics.toString()
        }

        fun javaFiles(dir: File) = dir.listFiles { _, name -> name.endsWith(".java") }?.sorted() ?: emptyList()

        val failures = TreeMap<String, String>()

        // 1. Shared packages used by the elements.
        for (name in listOf("SVGViewer", "tools", "RobotSimulator1")) {
            compile(javaFiles(File(outElements, name)), outElements)?.let { failures[name] = it }
        }

        // 2. Each src directory is compiled into its sibling bin directory.
        val srcDirs = outElements.walkTopDown()
            .filter { it.isDirectory && it.name.equals("src", ignoreCase = true) && javaFiles(it).isNotEmpty() }
            .sortedBy { it.absolutePath }
            .toList()
        val pool = Executors.newFixedThreadPool((Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 8))
        try {
            val results = srcDirs.map { srcDir ->
                val name = srcDir.parentFile.relativeTo(outElements).invariantSeparatorsPath
                name to pool.submit(
                    Callable {
                        val binDir = File(srcDir.parentFile, "bin").apply { mkdirs() }
                        val jars = binDir.listFiles { _, n -> n.endsWith(".jar") }?.toList() ?: emptyList()
                        compile(javaFiles(srcDir), binDir, listOf(srcDir, binDir) + jars)
                    }
                )
            }
            for ((name, result) in results) {
                result.get()?.let { failures[name] = it }
            }
        } finally {
            pool.shutdownNow()
            fileManagers.forEach { it.close() }
        }

        val unsupported = File(srcElements, "unsupported.txt").readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .associate { it.substringBefore("=").trim() to it.substringAfter("=").trim() }
        unsupported.filterKeys { it in failures }.forEach { (name, reason) ->
            logger.lifecycle("compileElements: $name is not supported: $reason")
        }
        val unexpected = failures.filterKeys { it !in unsupported }
        if (unexpected.isNotEmpty()) {
            val details = unexpected.entries.joinToString("\n") { "--- ${it.key}\n${it.value}" }
            throw GradleException("${unexpected.size} element(s) could not be compiled:\n$details")
        }
        val stale = unsupported.keys - failures.keys
        if (stale.isNotEmpty()) {
            throw GradleException("These elements compile and must be removed from elements/unsupported.txt: $stale")
        }
        logger.lifecycle(
            "compileElements: ${srcDirs.size - unsupported.size}/${srcDirs.size} element and driver directories compiled"
        )
    }
}

val createPortableApp = tasks.register("createPortableApp") {
    group = "distribution"
    description = "Create a relocatable portable app directory with custom JRE and elements"
    dependsOn(tasks.named("installDist"), createCustomRuntime, compileElements)

    doLast {
        val os = targetOs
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

/**
 * Without this entry macOS always reports the light appearance, so the theme can not follow the system settings.
 * jpackage fills in the name and version, therefore its file is extended instead of replaced.
 */
fun enableSystemAppearance(plist: File) {
    val key = "NSRequiresAquaSystemAppearance"
    val text = plist.readText()
    if (key in text) return
    val end = text.lastIndexOf("</dict>")
    require(end >= 0) { "Unexpected content in ${plist.absolutePath}" }
    plist.writeText(text.substring(0, end) + "  <key>$key</key>\n  <false/>\n " + text.substring(end))
}

val createAppImage = tasks.register("createAppImage") {
    group = "distribution"
    description = "Create a native jpackage app-image with bundled Java 17 runtime and elements"
    dependsOn(tasks.named("installDist"), createCustomRuntime, compileElements)

    doLast {
        require(macosTarget == null) { "jpackage can not build for another system. Use createMonolith." }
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

        execOperations.exec {
            commandLine(cmd)
        }

        if (os.isMacOsX) {
            enableSystemAppearance(File(destDir, "MyLibreLab.app/Contents/Info.plist"))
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

val createMonolith = tasks.register("createMonolith") {
    group = "distribution"
    description = "Create a single-file monolithic portable native executable embedding the JRE, app JARs, and compiled elements"
    dependsOn(createPortableApp)

    doLast {
        val os = targetOs
        val archRaw = macosTarget ?: System.getProperty("os.arch") ?: ""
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
        execOperations.exec {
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
        execOperations.exec {
            workingDir = srcDir
            environment("CGO_ENABLED", "0")
            environment("GOOS", goOs)
            environment("GOARCH", goArch)
            commandLine("go", "build", "-trimpath", "-ldflags=$ldflags", "-o", outBin.absolutePath, ".")
        }

        if (macosTarget != null) {
            // The JDK and the native libraries in the JARs keep the signatures of their authors.
            execOperations.exec {
                commandLine(
                    macosTool("rcodesign"), "sign", "--binary-identifier", outBin.name, outBin.absolutePath
                )
            }
            execOperations.exec {
                commandLine(
                    "python3", project.rootDir.resolve("packaging/macos/verify_monolith.py").absolutePath,
                    outBin.absolutePath, macosTarget
                )
            }
            println("Monolithic portable binary created: ${outBin.absolutePath} (${outBin.length() / (1024 * 1024)} MB)")
            return@doLast
        }

        if (os.isMacOsX) {
            execOperations.exec {
                commandLine("codesign", "--force", "--sign", "-", outBin.absolutePath)
            }
        }

        execOperations.exec {
            commandLine(outBin.absolutePath, "--verify")
        }
        println("Monolithic portable binary created & verified: ${outBin.absolutePath} (${outBin.length() / (1024 * 1024)} MB)")
    }
}
