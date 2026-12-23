package com.example.core;

import org.junit.jupiter.api.Test;
import org.tenonframework.core.thread.ThreadValue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies both storage backends of {@link ThreadValue} without depending on which JDK
 * runs the suite.
 *
 * @author Tang
 */
class ThreadValueTest {

    private static final ThreadValue<String> NAME = ThreadValue.newInstance();
    private static final ThreadValue<List<String>> INITIAL = ThreadValue.withInitial(ArrayList::new);

    @Test
    void backendMatchesJavaRuntime() {
        boolean expected = Runtime.version().feature() >= 25;
        assertEquals(expected, ThreadValue.scopedValueAvailable());
        assertEquals(expected ? "scoped-value" : "thread-local", ThreadValue.backend());
    }

    @Test
    void setGetRemoveAndIsBound() {
        ThreadValue<String> values = ThreadValue.newInstance();
        assertNull(values.get());
        assertFalse(values.isBound());
        values.set("value");
        assertEquals("value", values.get());
        assertTrue(values.isBound());
        values.remove();
        assertNull(values.get());
        assertFalse(values.isBound());
    }

    @Test
    void withInitialCreatesLazilyAndOncePerScope() {
        List<String> first = INITIAL.get();
        assertTrue(first.isEmpty());
        first.add("item");
        assertEquals(List.of("item"), INITIAL.get());
        assertSame(first, INITIAL.get());
        INITIAL.remove();
        List<String> next = INITIAL.get();
        assertTrue(next.isEmpty());
        assertFalse(first == next);
    }

    @Test
    void runWhereBindsAndRestoresOuterValue() {
        NAME.set("outer");
        List<String> seen = new ArrayList<>();
        NAME.runWhere("inner", () -> {
            seen.add(NAME.get());
            NAME.set("changed");
            seen.add(NAME.get());
        });
        assertEquals(List.of("inner", "changed"), seen);
        assertEquals("outer", NAME.get());
    }

    @Test
    void runWhereSupportsNesting() {
        NAME.set("outer");
        List<String> seen = new ArrayList<>();
        NAME.runWhere("level-1", () -> {
            seen.add(NAME.get());
            NAME.runWhere("level-2", () -> seen.add(NAME.get()));
            seen.add(NAME.get());
        });
        assertEquals(List.of("level-1", "level-2", "level-1"), seen);
        assertEquals("outer", NAME.get());
    }

    @Test
    void callWhereReturnsResultAndPropagatesFailure() throws Exception {
        NAME.set("outer");
        assertEquals("scoped!", NAME.callWhere("scoped", () -> NAME.get() + "!"));
        assertEquals("outer", NAME.get());
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> NAME.callWhere("bad", () -> {
                    throw new IllegalStateException("boom");
                }));
        assertEquals("boom", error.getMessage());
        assertEquals("outer", NAME.get());
    }

    @Test
    void callWherePropagatesCheckedException() {
        Exception error = assertThrows(Exception.class, () ->
                NAME.callWhere("bad", () -> {
                    throw new java.io.IOException("checked");
                }));
        assertEquals("checked", error.getMessage());
    }

    @Test
    void scopeWithPresetValueIsVisibleAndRestores() {
        NAME.set("outside");
        AtomicReference<String> inside = new AtomicReference<>();
        ThreadValue.scope().with(NAME, "preset").run(() -> {
            inside.set(NAME.get());
            NAME.set("mutated");
        });
        assertEquals("preset", inside.get());
        assertEquals("outside", NAME.get());
    }

    @Test
    void scopeIsolatesNestedScopes() {
        List<String> seen = new ArrayList<>();
        ThreadValue.scope().with(NAME, "outer").run(() -> {
            seen.add(NAME.get());
            ThreadValue.scope().with(NAME, "inner").run(() -> seen.add(NAME.get()));
            seen.add(NAME.get());
        });
        assertEquals(List.of("outer", "inner", "outer"), seen);
    }

    @Test
    void scopeCallReturnsResultAndPropagatesFailure() throws Exception {
        String result = ThreadValue.scope().with(NAME, "value").call(() -> NAME.get() + "!");
        assertEquals("value!", result);
        assertThrows(IllegalArgumentException.class, () ->
                ThreadValue.scope().with(NAME, "value").call((Callable<String>) () -> {
                    throw new IllegalArgumentException("nope");
                }));
    }

    @Test
    void valuesAreIsolatedBetweenThreads() throws Exception {
        NAME.set("main");
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch bothSet = new CountDownLatch(2);
            Future<String> first = pool.submit(() -> {
                NAME.set("first");
                bothSet.countDown();
                bothSet.await(5, TimeUnit.SECONDS);
                return NAME.get();
            });
            Future<String> second = pool.submit(() -> {
                NAME.set("second");
                bothSet.countDown();
                bothSet.await(5, TimeUnit.SECONDS);
                return NAME.get();
            });
            assertEquals("first", first.get(10, TimeUnit.SECONDS));
            assertEquals("second", second.get(10, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
        assertEquals("main", NAME.get());
    }

    @Test
    void scopeBindingsDoNotLeakToLaterTasks() throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            pool.submit(() -> ThreadValue.scope().with(NAME, "task-1").run(() -> {
                assertEquals("task-1", NAME.get());
                NAME.set("mutated-in-task-1");
            })).get(10, TimeUnit.SECONDS);
            String second = pool.submit(() -> ThreadValue.scope().call(() -> NAME.get()))
                    .get(10, TimeUnit.SECONDS);
            // Scoped Values unbind automatically; the ThreadLocal backend restores the
            // previous slot when a scope.with() scope exits. Neither leaks to the next task.
            // Without a structured scope, ThreadLocal callers still need an explicit remove().
            assertNull(second);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void exceptionInsideScopeStillUnbinds() {
        NAME.set("outside");
        assertThrows(IllegalStateException.class, () -> ThreadValue.scope().with(NAME, "scoped").run(() -> {
            assertEquals("scoped", NAME.get());
            throw new IllegalStateException("failed");
        }));
        assertEquals("outside", NAME.get());
    }
}
