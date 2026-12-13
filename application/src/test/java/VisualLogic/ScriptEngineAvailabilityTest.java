package VisualLogic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import javax.script.Bindings;
import javax.script.ScriptContext;
import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;

import org.junit.jupiter.api.Test;

class ScriptEngineAvailabilityTest {

    @Test
    void javascriptScriptEngineIsAvailableOnJdk17() throws Exception {
        ScriptEngine engine = new ScriptEngineManager().getEngineByName("javascript");
        assertNotNull(engine, "Expected standalone OpenJDK Nashorn javascript ScriptEngine on JDK 17+");
        Bindings bindings = engine.getBindings(ScriptContext.ENGINE_SCOPE);
        bindings.put("tempF", 79.0);
        Object result = engine.eval("tempF >= 78.5", bindings);
        assertEquals(Boolean.TRUE, result);
    }
}
