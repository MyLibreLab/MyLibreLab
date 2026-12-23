import java.io.File
import javax.inject.Inject
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.IgnoreEmptyDirectories
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Nested
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.SkipWhenEmpty
import org.gradle.api.tasks.TaskAction
import org.gradle.jvm.toolchain.JavaLauncher
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault

/**
 * Checks or formats Kotlin files with ktlint in a separate process, which uses the Java version of the toolchain.
 * The step of Autostyle runs ktlint inside of Gradle, but the supported versions of ktlint fail with Java 25.
 */
@DisableCachingByDefault(because = "The check is fast and the format changes the sources")
abstract class Ktlint @Inject constructor(private val execOperations: ExecOperations) : DefaultTask() {

    @get:Classpath
    abstract val ktlintClasspath: ConfigurableFileCollection

    @get:InputFiles
    @get:SkipWhenEmpty
    @get:IgnoreEmptyDirectories
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:Input
    abstract val disabledRules: ListProperty<String>

    @get:Input
    abstract val format: Property<Boolean>

    @get:Nested
    abstract val launcher: Property<JavaLauncher>

    @get:Internal
    val workingDir: File = project.projectDir

    init {
        group = "verification"
        format.convention(false)
        // The check has no output files. It only needs to run again if an input changes.
        outputs.upToDateWhen { !format.get() }
    }

    @TaskAction
    fun run() {
        execOperations.javaexec {
            executable = launcher.get().executablePath.asFile.path
            classpath = ktlintClasspath
            mainClass.set("com.pinterest.ktlint.Main")
            workingDir = this@Ktlint.workingDir
            if (format.get()) args("--format")
            if (disabledRules.get().isNotEmpty()) args("--disabled_rules=" + disabledRules.get().joinToString(","))
            args(sources.files.map { it.relativeTo(this@Ktlint.workingDir).invariantSeparatorsPath }.sorted())
        }
    }
}
