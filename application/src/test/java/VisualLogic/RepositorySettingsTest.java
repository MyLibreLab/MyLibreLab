package VisualLogic;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/**
 * Packages contain code which is run, so the program must not ask a server which nobody has chosen.
 */
class RepositorySettingsTest {

    @Test
    void noPackageServerIsSetByDefault() {
        assertEquals("", new Settings().getRepository_domain());
    }

    @Test
    void theFormerDefaultServerIsNotUsed() {
        Settings settings = new Settings();
        for (String former : new String[] {"https://myopenlab.de", "http://myopenlab.de",
                "https://www.myopenlab.de/"}) {
            settings.setRepository_domain(former);
            assertEquals("", settings.getRepository_domain(), former);
        }
    }

    @Test
    void aChosenServerIsKept() {
        Settings settings = new Settings();
        settings.setRepository_domain("https://packages.example.org");
        assertEquals("https://packages.example.org", settings.getRepository_domain());
    }
}
