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
    void testConcurrentRequestsReturnEveryServiceOnce() throws Exception {
        java.util.concurrent.ExecutorService threads = java.util.concurrent.Executors.newFixedThreadPool(8);
        try {
            java.util.List<java.util.concurrent.Future<java.util.Set<Class<?>>>> results = new java.util.ArrayList<>();
            for (int i = 0; i < 8; i++) {
                results.add(threads.submit(() -> {
                    java.util.Set<Class<?>> types = new java.util.HashSet<>();
                    for (AnAction action : ServiceManager.getAllServices(AnAction.class)) {
                        Assertions.assertTrue(types.add(action.getClass()), "Created twice: " + action.getClass());
                    }
                    return types;
                }));
            }
            for (var result : results) {
                Assertions.assertEquals(results.get(0).get(), result.get());
            }
        } finally {
            threads.shutdownNow();
        }
    }

    @Test
    void testActionManagerTopicInitDoesNotCycle() {
        Assertions.assertNotNull(ActionManager.createTopic());
        Assertions.assertNotNull(ActionManager.INSTANCE);
    }
}
