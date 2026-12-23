package org.tenonframework.core.thread;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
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

        private final Map<ThreadValue<?>, Object> values = new LinkedHashMap<>();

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
                Object value = values.get(holder);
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
        private static final Method NEW_INSTANCE = method(KEY_CLASS, "newInstance");
        private static final Method WHERE = method(KEY_CLASS, "where", KEY_CLASS, Object.class);
        private static final Method GET = method(KEY_CLASS, "get");
        private static final Method IS_BOUND = method(KEY_CLASS, "isBound");
        private static final Method CARRIER_WHERE = method(CARRIER_CLASS, "where", KEY_CLASS, Object.class);
        private static final Method CARRIER_RUN = method(CARRIER_CLASS, "run", Runnable.class);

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

        private static Method method(Class<?> type, String name, Class<?>... parameters) {
            try {
                return type.getMethod(name, parameters);
            } catch (NoSuchMethodException e) {
                throw new IllegalStateException("Unsupported Scoped Value API: " + name, e);
            }
        }

        private static Object newInstance() {
            return invoke(NEW_INSTANCE, null);
        }

        private static Object slot(Object key) {
            if (!((Boolean) invoke(IS_BOUND, key))) {
                return null;
            }
            return invoke(GET, key);
        }

        private static Object where(Object carrier, Object key, Object slot) {
            return carrier == null
                    ? invoke(WHERE, null, key, slot)
                    : invoke(CARRIER_WHERE, carrier, key, slot);
        }

        private static void run(Object carrier, Runnable task) {
            try {
                CARRIER_RUN.invoke(carrier, task);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("Cannot enter a Scoped Value scope", e);
            } catch (InvocationTargetException e) {
                Throwable cause = e.getCause();
                if (cause instanceof RuntimeException) {
                    throw (RuntimeException) cause;
                }
                if (cause instanceof Error) {
                    throw (Error) cause;
                }
                throw new IllegalStateException(cause);
            }
        }

        private static Object invoke(Method method, Object target, Object... args) {
            try {
                return method.invoke(target, args);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("Cannot access Scoped Value API: " + method.getName(), e);
            } catch (InvocationTargetException e) {
                Throwable cause = e.getCause();
                if (cause instanceof RuntimeException) {
                    throw (RuntimeException) cause;
                }
                if (cause instanceof Error) {
                    throw (Error) cause;
                }
                throw new IllegalStateException(cause);
            }
        }
    }
}
