import com.diffplug.spotless.extra.eclipse.java.EclipseJdtFormatterStepImpl
import com.github.autostyle.FormatterFunc
import com.github.autostyle.FormatterProperties
import com.github.autostyle.FormatterStep
import com.github.autostyle.ThrowingEx
import java.io.File
import java.util.Properties
import java.util.TreeMap

/**
 * Formats Java code with the formatter of Eclipse 4.13.
 * Autostyle contained this step up to version 3, which does not work with recent Java versions.
 */
fun eclipseJavaFormatterStep(configFile: File): FormatterStep = FormatterStep.createLazy(
    "eclipse jdt formatter",
    // The settings are the state of the step, so the files are checked again if they change.
    ThrowingEx.Supplier {
        TreeMap<String, String>().apply {
            FormatterProperties.from(configFile).properties.forEach { (key, value) -> put("$key", "$value") }
        }
    },
    ThrowingEx.Function { settings ->
        val formatter = EclipseJdtFormatterStepImpl(Properties().apply { putAll(settings) })
        FormatterFunc { formatter.format(it) }
    }
)
