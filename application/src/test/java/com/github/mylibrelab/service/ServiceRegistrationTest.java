package com.github.mylibrelab.service;

import java.util.stream.StreamSupport;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import com.github.mylibrelab.annotations.ProviderForProvider;
import com.github.mylibrelab.lifecycle.AppLifecycleListener;
import com.github.mylibrelab.settings.api.SettingsContainerProvider;

class ServiceRegistrationTest {

    private static long count(final Iterable<?> iterable) {
        return StreamSupport.stream(iterable.spliterator(), false).count();
    }

    @Test
    void testKaptServicesRegistered() {
        Assertions.assertTrue(count(ServiceManager.getAllServices(AppLifecycleListener.class)) >= 1,
                "Expected AppLifecycleListener services to be registered via kapt");
        Assertions.assertTrue(count(ServiceManager.getAllServices(SettingsContainerProvider.class)) >= 3,
                "Expected SettingsContainerProvider services to be registered via kapt");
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
                    for (SettingsContainerProvider service : ServiceManager
                            .getAllServices(SettingsContainerProvider.class)) {
                        Assertions.assertTrue(types.add(service.getClass()), "Created twice: " + service.getClass());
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
}
