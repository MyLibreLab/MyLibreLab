import com.github.autostyle.gradle.BaseFormatExtension
import com.github.vlsi.gradle.crlf.CrLfSpec
import com.github.vlsi.gradle.crlf.LineEndings
import com.github.vlsi.gradle.properties.dsl.props
import name.remal.gradle_plugins.sonarlint.SonarLint
import name.remal.gradle_plugins.sonarlint.SonarLintExtension
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.jetbrains.kotlin.gradle.dsl.JvmDefaultMode
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.plugin.KaptExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    id("com.github.autostyle")
    id("com.github.vlsi.crlf")
    id("com.github.vlsi.gradle-extensions")
    id("org.sonarqube")
    id("name.remal.sonarlint") apply false
    kotlin("jvm") apply false
    kotlin("kapt") apply false
}

val String.v: String get() = rootProject.extra["$this.version"] as String
val projectVersion = "MyLibreLab".v

val enableMavenLocal by props()
val skipAutostyle by props()
val skipSonarlint by props()

println("Building: MyLibreLab $projectVersion")
println("     JDK: " + System.getProperty("java.home"))

fun BaseFormatExtension.cleanWhitespace() {
    trimTrailingWhitespace()
    endWithNewline()
}

fun BaseFormatExtension.configFilter(init: PatternFilterable.() -> Unit) {
    filter {
        // Autostyle does not support gitignore yet https://github.com/autostyle/autostyle/issues/13
        exclude("out/**")
        if (project == rootProject) {
            exclude("gradlew*", "gradle/**", "elements/**", "distribution/**", "packaging/**")
        } else {
            exclude("bin/**")
        }
        init()
    }
}

/** Adds tasks which check or format the files with ktlint to autostyleCheck and autostyleApply. */
fun Project.ktlint(name: String, ktlintVersion: String, files: FileCollection, vararg disabled: String) {
    apply(plugin = "jvm-toolchains")
    val ktlintConfiguration = configurations.create("ktlint$name") {
        isCanBeConsumed = false
    }
    dependencies.add(ktlintConfiguration.name, "com.pinterest:ktlint:$ktlintVersion")

    fun register(taskName: String, applyFormat: Boolean) = tasks.register<Ktlint>(taskName) {
        ktlintClasspath.from(ktlintConfiguration)
        sources.from(files)
        // ktlint reads its settings from this file.
        inputs.file(rootProject.file(".editorconfig"))
        disabledRules.addAll(*disabled)
        format.set(applyFormat)
        launcher.set(
            project.the<JavaToolchainService>().launcherFor {
                languageVersion.set(JavaLanguageVersion.of(17))
            }
        )
    }

    val apply = register("ktlint${name}Apply", true)
    val check = register("ktlint${name}Check", false)
    check.configure { mustRunAfter(apply) }
    tasks.named("autostyleApply") { dependsOn(apply) }
    tasks.named("autostyleCheck") { dependsOn(check) }
}

allprojects {
    version = projectVersion

    repositories {
        if (enableMavenLocal) {
            mavenLocal()
        }
        mavenCentral()
        maven {
            url = uri("https://oss.sonatype.org/content/repositories/snapshots/")
        }
    }

    configurations.all {
        resolutionStrategy.cacheChangingModulesFor(0, "seconds")
    }

    if (!skipSonarlint) {
        apply(plugin = "name.remal.sonarlint")
        val allowSonarlintFailures by props()
        configure<SonarLintExtension> {
            ignoredPaths.addAll(
                "**/BasisStatus/**",
                "**/codeeditor/**",
                "**/create_new_group/**",
                "**/CustomColorPicker/**",
                "**/de/myopenlab/update/**",
                "**/MyGraph/**",
                "**/MyParser/**",
                "**/ParserCode/**",
                "**/Peditor/**",
                "**/projectfolder/**",
                "**/SimpleFileSystem/**",
                "**/SimulatorSocket/**",
                "**/VisualLogic/**",
                "**/ziputils/**"
            )
            rules {
                disable(
                    // Ignore [Fields in a "Serializable" class should either be transient or serializable]
                    // We do not plan to use serialization, but most swing components declare that they are.
                    "java:S1948",
                    // Ignore [Inheritance tree of classes should not be too deep]
                    // Extending JComponent will break this rule.
                    "java:S110",
                    // Some classes benefit from more descriptive generic type parameters.
                    "java:S119",
                    // Rules which did not exist in SonarLint 4.15. The existing code does not comply with them.
                    "java:S6201",
                    "java:S6204",
                    "java:S6548",
                    "java:S7158",
                    "kotlin:S1874",
                    "kotlin:S6517",
                    "kotlin:S6518",
                    "kotlin:S6524",
                    "kotlin:S6528",
                    "kotlin:S6529",
                    "kotlin:S6532",
                    "kotlin:S6558"
                )
                // Existing findings which were not detected by SonarLint 4.15.
                mapOf(
                    "java:S3516" to "**/ServiceProcessor.java",
                    "java:S3824" to "**/ActionManager.java",
                    "java:S4507" to "**/ProviderProcessor.java",
                    "kotlin:S1172" to "**/settings/api/Properties.kt"
                ).forEach { (rule, path) ->
                    rule(rule) { ignoredPaths.add(path) }
                }
            }
        }
        tasks.withType<SonarLint>().configureEach {
            ignoreFailures = allowSonarlintFailures
        }
    }

    if (!skipAutostyle) {
        apply(plugin = "com.github.autostyle")

        ktlint("Gradle", "0.36.0", fileTree(projectDir) { include("*.gradle.kts", "gradle/*.gradle.kts") })
        autostyle {
            format("properties") {
                configFilter {
                    include("**/*.properties")
                    exclude("**/gradle.properties")
                }
                cleanWhitespace()
            }
            format("configs") {
                configFilter {
                    include("**/*.sh", "**/*.bsh", "**/*.cmd", "**/*.bat")
                    exclude("**/*.xsd", "**/*.xsl", "**/*.xml")
                    exclude("**/*.yml")
                    exclude("**/*.eclipseformat.xml")
                }
                cleanWhitespace()
            }
            format("markdown") {
                filter.include("**/*.md")
                endWithNewline()
            }
        }
        plugins.withType<JavaBasePlugin> {
            autostyle {
                kotlin {
                    cleanWhitespace()
                }
            }
            ktlint("Kotlin", "0.39.0", fileTree("src") { include("**/*.kt") }, "no-wildcard-imports")
        }
        plugins.withType<JavaPlugin> {
            autostyle {
                java {
                    importOrder("java", "javax", "org", "com", "")
                    addStep(FixedRemoveUnusedImportsStep())

                    addStep(eclipseJavaFormatterStep(rootProject.file("config/style.eclipseformat.xml")))
                    cleanWhitespace()
                }
            }
        }
    }

    tasks.withType<AbstractArchiveTask>().configureEach {
        // Ensure builds are reproducible
        isPreserveFileTimestamps = false
        isReproducibleFileOrder = true
        dirPermissions { unix("775") }
        filePermissions { unix("664") }
    }

    plugins.withType<JavaLibraryPlugin> {
        dependencies {
            val bom = platform(project(":mylibrelab-dependencies-bom"))
            "api"(bom)
            "annotationProcessor"(bom)
        }
    }

    extensions.findByType(KaptExtension::class)?.run {
        dependencies {
            "kapt"(platform(project(":mylibrelab-dependencies-bom")))
        }
        includeCompileClasspath = false
    }

    tasks.withType<KotlinCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            jvmDefault.set(JvmDefaultMode.NO_COMPATIBILITY)
        }
    }

    plugins.withType<JavaPlugin> {

        tasks {
            withType<JavaCompile> {
                options.encoding = "UTF-8"
            }
            withType<Test> {
                // Use junit platform for unit tests
                useJUnitPlatform()
            }
            withType<Jar>().configureEach {
                manifest {
                    attributes["Bundle-License"] = "GPL-3.0"
                    attributes["Implementation-Title"] = project.name
                    attributes["Implementation-Version"] = project.version
                    attributes["Specification-Vendor"] = "MyLibreLab"
                    attributes["Specification-Version"] = project.version
                    attributes["Specification-Title"] = "MyLibreLab"
                    attributes["Implementation-Vendor"] = "MyLibreLab"
                    attributes["Implementation-Vendor-Id"] = "com.github.mylibrelab"
                }

                CrLfSpec(LineEndings.LF).run {
                    into("META-INF") {
                        filteringCharset = "UTF-8"
                        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
                        // This includes either project-specific license, or a default one
                        if (file("$projectDir/LICENSE").exists()) {
                            textFrom("$projectDir/LICENSE")
                        } else {
                            textFrom("$rootDir/LICENSE")
                        }
                    }
                }
            }
        }
    }
}

subprojects {
    pluginManager.withPlugin("java") {
        extensions.configure<JavaPluginExtension> {
            toolchain.languageVersion.set(JavaLanguageVersion.of(17))
        }
    }
}
