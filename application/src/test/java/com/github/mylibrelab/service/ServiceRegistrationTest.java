package com.github.mylibrelab.service;

import java.util.stream.StreamSupport;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import com.github.mylibrelab.action.ActionManager;
import com.github.mylibrelab.action.AnAction;
import com.github.mylibrelab.annotations.ProviderForProvider;
import com.github.mylibrelab.lifecycle.AppLifecycleListener;
import com.github.mylibrelab.settings.api.SettingsContainerProvider;
import com.github.mylibrelab.ui.module.ApplicationModule;

class ServiceRegistrationTest {

    private static long count(final Iterable<?> iterable) {
        return StreamSupport.stream(iterable.spliterator(), false).count();
    }

    @Test
    void testKaptServicesRegistered() {
        Assertions.assertTrue(count(ServiceManager.getAllServices(AppLifecycleListener.class)) >= 2,
                "Expected AppLifecycleListener services to be registered via kapt");
        Assertions.assertTrue(count(ServiceManager.getAllServices(AnAction.class)) >= 30,
                "Expected AnAction services to be registered via kapt");
        Assertions.assertTrue(count(ServiceManager.getAllServices(SettingsContainerProvider.class)) >= 3,
                "Expected SettingsContainerProvider services to be registered via kapt");
        Assertions.assertTrue(count(ServiceManager.getAllServices(ApplicationModule.class)) >= 1,
                "Expected ApplicationModule services to be registered via kapt");
        Assertions.assertTrue(count(ServiceManager.getAllServices(ProviderForProvider.class)) >= 2,
                "Expected ProviderForProvider services to be registered via kapt");
    }

    @Test
    void testActionManagerTopicInitDoesNotCycle() {
        Assertions.assertNotNull(ActionManager.createTopic());
        Assertions.assertNotNull(ActionManager.INSTANCE);
    }
}
