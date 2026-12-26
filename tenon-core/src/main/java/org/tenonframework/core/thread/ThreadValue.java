package org.tenonframework.core.thread;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

/**
 * A per-context value holder backed by JDK 25 Scoped Values when available, and by
 * {@link ThreadLocal} otherwise.
 *
 * <p>On Java 25 and later the holder creates a {@code java.lang.ScopedValue} through
 * reflection (the framework is compiled with {@code --release 17}) and binds a mutable
 * slot in a structured scope created by {@link #scope()} or {@link #runWhere(Object, Runnable)}.
 * Values are then confined to that scope instead of a thread, so they cannot leak when a
 * pooled or virtual thread is reused. Outside such a scope, and on Java 17 to 24, the same
 * API falls back to a {@link ThreadLocal} slot, which keeps the usual
 * {@code set}/{@code get}/{@code remove} semantics.</p>
 *
 * <p>The mutable slot bridges the two models: a Scoped Value is immutable for the duration
 * of its scope, while framework code needs to replace or clear the current value. Binding
 * a slot once per scope preserves ThreadLocal-like behavior without re-binding the key.</p>
 *
 * <p>Example:</p>
 * <pre>
 * private static final ThreadValue&lt;Context&gt; CURRENT = ThreadValue.newInstance();
 *
 * ThreadValue.scope().run(() -&gt; {
 *     CURRENT.set(context);
 *     controller.invoke();     // CURRENT.get() works anywhere in this scope
 * });                          // the binding disappears automatically
 * </pre>
 *
 * @param <T> the value type
 * @author Tang
 */
public final class ThreadValue<T> {

    private static final boolean SCOPED = Runtime.version().feature() >= 25 && Scoped.available();
    private static final String BACKEND = SCOPED ? "scoped-value" : "thread-local";
    private static final CopyOnWriteArrayList<ThreadValue<?>> INSTANCES = new CopyOnWriteArrayList<>();

    private final Supplier<? extends T> initial;
    private final Object scopedKey;
    private final ThreadLocal<Slot<T>> fallback = new ThreadLocal<>();

    private ThreadValue(Supplier<? extends T> initial) {
        this.initial = initial;
        Object key = null;
        if (SCOPED) {
            try {
                key = Scoped.newInstance();
            } catch (Throwable ignored) {
                // A partially incompatible runtime still gets a usable ThreadLocal holder.
            }
        }
        this.scopedKey = key;
        INSTANCES.add(this);
    }

    /**
     * Creates a holder with no initial value.
     * @param <T> the value type
     * @return a new holder
     */
    public static <T> ThreadValue<T> newInstance() {
        return new ThreadValue<>(null);
    }

    /**
     * Creates a holder whose value is lazily initialized on the first {@link #get()}.
     * @param initial the value supplier
     * @param <T> the value type
     * @return a new holder
     */
    public static <T> ThreadValue<T> withInitial(Supplier<? extends T> initial) {
        return new ThreadValue<>(initial);
    }

    /**
     * Returns whether the current runtime supports JDK 25 Scoped Values.
     * @return {@code true} when Scoped Values back the holders
     */
    public static boolean scopedValueAvailable() {
        return SCOPED;
    }

    /**
     * Returns the active storage backend, either {@code scoped-value} or {@code thread-local}.
     * @return the backend name
     */
    public static String backend() {
        return BACKEND;
    }

    /**
     * Returns the value of the current scope or thread, or {@code null} when unbound.
     * @return the value
     */
    public T get() {
        Slot<T> slot = currentSlot(true);
        if (slot.bound) {
            return slot.value;
        }
        if (initial == null) {
            return null;
        }
        T value = initial.get();
        slot.value = value;
        slot.bound = true;
        return value;
    }

    /**
     * Replaces the value of the current scope or thread.
     * @param value the value, may be {@code null}
     */
    public void set(T value) {
        Slot<T> slot = currentSlot(true);
        slot.value = value;
        slot.bound = true;
    }

    /**
     * Clears the value of the current scope or thread.
     */
    public void remove() {
        if (scopedKey != null) {
            Object scoped = Scoped.slot(scopedKey);
            if (scoped != null) {
                castSlot(scoped).clear();
                return;
            }
        }
        fallback.remove();
    }

    /**
     * Returns whether a value is currently bound.
     * @return the result
     */
    public boolean isBound() {
        Slot<T> slot = currentSlot(false);
        return slot != null && slot.bound;
    }

    /**
     * Runs a task with the given value bound in a new structured scope.
     * @param value the value
     * @param task the task
     */
    public void runWhere(T value, Runnable task) {
        if (scopedKey != null) {
            Scoped.run(Scoped.where(null, scopedKey, new Slot<>(value)), task);
            return;
        }
        Slot<T> saved = fallback.get();
        fallback.set(new Slot<>(value));
        try {
            task.run();
        } finally {
            restore(saved);
        }
    }

    /**
     * Calls a task with the given value bound in a new structured scope.
     * @param value the value
     * @param task the task
     * @param <R> the result type
     * @return the task result
     * @throws Exception when the task fails
     */
    public <R> R callWhere(T value, Callable<R> task) throws Exception {
        Object[] result = new Object[1];
        Throwable[] failure = new Throwable[1];
        runWhere(value, () -> {
            try {
                result[0] = task.call();
            } catch (Throwable t) {
                failure[0] = t;
            }
        });
        rethrow(failure[0]);
        return (R) result[0];
    }

    /**
     * Creates a structured scope that binds a fresh slot for every registered holder.
     * Use {@link Scope#run(Runnable)} or {@link Scope#call(Callable)} to execute work in it.
     * @return a new scope
     */
    public static Scope scope() {
        return new Scope();
    }

    /**
     * Runs a task in a structured scope binding a fresh slot for every registered holder.
     * This is the allocation-free entry point for request dispatch, avoiding the temporary
     * {@link Scope} builder and its map when no holder is pre-bound.
     * @param task the task
     */
    public static void runInScope(Runnable task) {
        if (!SCOPED) {
            task.run();
            return;
        }
        Object carrier = null;
        for (ThreadValue<?> holder : INSTANCES) {
            if (holder.scopedKey != null) {
                carrier = Scoped.where(carrier, holder.scopedKey, new Slot<>());
            }
        }
        if (carrier == null) {
            task.run();
            return;
        }
        Scoped.run(carrier, task);
    }

    private Slot<T> currentSlot(boolean create) {
        if (scopedKey != null) {
            Object scoped = Scoped.slot(scopedKey);
            if (scoped != null) {
                return castSlot(scoped);
            }
        }
        Slot<T> slot = fallback.get();
        if (slot == null && create) {
            slot = new Slot<>();
            fallback.set(slot);
        }
        return slot;
    }

    @SuppressWarnings("unchecked")
    private Slot<T> castSlot(Object slot) {
        return (Slot<T>) slot;
    }

    private void restore(Slot<T> saved) {
        if (saved == null) {
            fallback.remove();
        } else {
            fallback.set(saved);
        }
    }

    private Slot<T> replaceSlot(Slot<T> slot) {
        Slot<T> saved = fallback.get();
        fallback.set(slot);
        return saved;
    }

    private static void rethrow(Throwable failure) throws Exception {
        if (failure == null) {
            return;
        }
        if (failure instanceof Exception) {
            throw (Exception) failure;
        }
        if (failure instanceof Error) {
            throw (Error) failure;
        }
        throw new IllegalStateException(failure);
    }

    /**
     * A structured execution scope created by {@link ThreadValue#scope()}.
     *
     * @author Tang
     */
    public static final class Scope {

        private Map<ThreadValue<?>, Object> values;

        private Scope() {
        }

        /**
         * Pre-binds a value for one holder when the scope starts.
         * @param key the holder
         * @param value the value
         * @param <T> the value type
         * @return this scope
         */
        public <T> Scope with(ThreadValue<T> key, T value) {
            if (values == null) {
                values = new LinkedHashMap<>();
            }
            values.put(key, value);
            return this;
        }

        /**
         * Runs a task inside this scope.
         * @param task the task
         */
        public void run(Runnable task) {
            if (!SCOPED) {
                runWithThreadLocal(task);
                return;
            }
            Object carrier = null;
            for (ThreadValue<?> holder : INSTANCES) {
                if (holder.scopedKey == null) {
                    continue;
                }
                Object value = values == null ? null : values.get(holder);
                Slot<?> slot = value == null ? new Slot<>() : new Slot<>(value);
                carrier = Scoped.where(carrier, holder.scopedKey, slot);
            }
            if (carrier == null) {
                task.run();
                return;
            }
            Scoped.run(carrier, task);
        }

        /**
         * Calls a task inside this scope.
         * @param task the task
         * @param <R> the result type
         * @return the task result
         * @throws Exception when the task fails
         */
        public <R> R call(Callable<R> task) throws Exception {
            Object[] result = new Object[1];
            Throwable[] failure = new Throwable[1];
            run(() -> {
                try {
                    result[0] = task.call();
                } catch (Throwable t) {
                    failure[0] = t;
                }
            });
            rethrow(failure[0]);
            return (R) result[0];
        }

        private void runWithThreadLocal(Runnable task) {
            if (values == null) {
                task.run();
                return;
            }
            Map<ThreadValue<?>, Slot<?>> saved = new LinkedHashMap<>();
            for (Map.Entry<ThreadValue<?>, Object> entry : values.entrySet()) {
                saved.put(entry.getKey(), replace(entry.getKey(), entry.getValue()));
            }
            try {
                task.run();
            } finally {
                for (Map.Entry<ThreadValue<?>, Slot<?>> entry : saved.entrySet()) {
                    restore(entry.getKey(), entry.getValue());
                }
            }
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        private static Slot<?> replace(ThreadValue<?> holder, Object value) {
            return ((ThreadValue) holder).replaceSlot(new Slot(value));
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        private static void restore(ThreadValue<?> holder, Slot<?> saved) {
            ((ThreadValue) holder).restore(saved);
        }
    }

    /**
     * Mutable value cell bound by a Scoped Value or a ThreadLocal.
     *
     * @param <T> the value type
     * @author Tang
     */
    private static final class Slot<T> {
        private T value;
        private boolean bound;

        private Slot() {
        }

        private Slot(T value) {
            this.value = value;
            this.bound = true;
        }

        private void clear() {
            this.value = null;
            this.bound = false;
        }
    }

    /**
     * Reflection bridge to {@code java.lang.ScopedValue}, loaded only on Java 25 and later.
     * Referencing the type directly would break the Java 17 compilation baseline.
     *
     * @author Tang
     */
    private static final class Scoped {

        private static final Class<?> KEY_CLASS = load("java.lang.ScopedValue");
        private static final Class<?> CARRIER_CLASS = load("java.lang.ScopedValue$Carrier");
        private static final MethodHandle NEW_INSTANCE = findStatic(KEY_CLASS, "newInstance",
                MethodType.methodType(KEY_CLASS), MethodType.methodType(Object.class));
        private static final MethodHandle IS_BOUND = findVirtual(KEY_CLASS, "isBound",
                MethodType.methodType(boolean.class), MethodType.methodType(boolean.class, Object.class));
        private static final MethodHandle GET = findVirtual(KEY_CLASS, "get",
                MethodType.methodType(Object.class), MethodType.methodType(Object.class, Object.class));
        private static final MethodHandle WHERE = findStatic(KEY_CLASS, "where",
                MethodType.methodType(CARRIER_CLASS, KEY_CLASS, Object.class),
                MethodType.methodType(Object.class, Object.class, Object.class));
        private static final MethodHandle CARRIER_WHERE = findVirtual(CARRIER_CLASS, "where",
                MethodType.methodType(CARRIER_CLASS, KEY_CLASS, Object.class),
                MethodType.methodType(Object.class, Object.class, Object.class, Object.class));
        private static final MethodHandle CARRIER_RUN = findVirtual(CARRIER_CLASS, "run",
                MethodType.methodType(void.class, Runnable.class),
                MethodType.methodType(void.class, Object.class, Runnable.class));

        private Scoped() {
        }

        private static boolean available() {
            try {
                Class.forName("java.lang.ScopedValue");
                Class.forName("java.lang.ScopedValue$Carrier");
                return true;
            } catch (Throwable t) {
                return false;
            }
        }

        private static Class<?> load(String name) {
            try {
                return Class.forName(name);
            } catch (Throwable t) {
                throw new IllegalStateException("Scoped Values are not available", t);
            }
        }

        private static MethodHandle findStatic(Class<?> type, String name,
                                               MethodType signature, MethodType erased) {
            try {
                return MethodHandles.publicLookup().findStatic(type, name, signature).asType(erased);
            } catch (NoSuchMethodException | IllegalAccessException e) {
                throw new IllegalStateException("Unsupported Scoped Value API: " + name, e);
            }
        }

        private static MethodHandle findVirtual(Class<?> type, String name,
                                                MethodType signature, MethodType erased) {
            try {
                return MethodHandles.publicLookup().findVirtual(type, name, signature).asType(erased);
            } catch (NoSuchMethodException | IllegalAccessException e) {
                throw new IllegalStateException("Unsupported Scoped Value API: " + name, e);
            }
        }

        private static Object newInstance() {
            try {
                return NEW_INSTANCE.invokeExact();
            } catch (Throwable t) {
                throw rethrow(t);
            }
        }

        private static Object slot(Object key) {
            try {
                boolean bound = (boolean) IS_BOUND.invokeExact(key);
                if (!bound) {
                    return null;
                }
                return GET.invokeExact(key);
            } catch (Throwable t) {
                throw rethrow(t);
            }
        }

        private static Object where(Object carrier, Object key, Object slot) {
            try {
                return carrier == null
                        ? WHERE.invokeExact(key, slot)
                        : CARRIER_WHERE.invokeExact(carrier, key, slot);
            } catch (Throwable t) {
                throw rethrow(t);
            }
        }

        private static void run(Object carrier, Runnable task) {
            try {
                CARRIER_RUN.invokeExact(carrier, task);
            } catch (Throwable t) {
                throw rethrow(t);
            }
        }

        private static RuntimeException rethrow(Throwable t) {
            if (t instanceof RuntimeException) {
                return (RuntimeException) t;
            }
            if (t instanceof Error) {
                throw (Error) t;
            }
            return new IllegalStateException("Cannot access Scoped Value API", t);
        }
    }
}
