package org.tenonframework.core.tool;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests for scoped override property isolation.
 *
 * @author Tang
 */
class PlaceholderResolverOverrideIsolationTest {

    @AfterEach
    void clear() {
        PlaceholderResolver.clearOverrideProperties();
    }

    @Test
    void clearingOverridesOnAnotherThreadDoesNotAffectActiveOverrides() throws Exception {
        CountDownLatch set = new CountDownLatch(1);
        CountDownLatch cleared = new CountDownLatch(1);
        AtomicReference<String> valueAfterClear = new AtomicReference<>();
        AtomicReference<String> otherThreadValue = new AtomicReference<>();

        Thread owner = new Thread(() -> {
            PlaceholderResolver.setOverrideProperties("tenon.isolation.key=thread-a");
            set.countDown();
            try {
                assertTrue(cleared.await(5, TimeUnit.SECONDS));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            valueAfterClear.set(PlaceholderResolver.externalValue("tenon.isolation.key"));
            PlaceholderResolver.clearOverrideProperties();
        });
        owner.start();
        assertTrue(set.await(5, TimeUnit.SECONDS));
        otherThreadValue.set(PlaceholderResolver.externalValue("tenon.isolation.key"));
        PlaceholderResolver.clearOverrideProperties();
        cleared.countDown();
        owner.join(5000);

        assertEquals("thread-a", valueAfterClear.get(),
                "another thread clearing overrides must not clear this thread's override");
        assertEquals(null, otherThreadValue.get(),
                "overrides must not leak to unrelated threads");
    }
}
