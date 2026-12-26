package org.tenonframework.web.codec;

import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;

import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Fixed-size business pool with a bounded FIFO queue and queue-wait deadline enforcement.
 *
 * <p>Under normal load no per-request {@code ScheduledFuture} is created: each queued task is
 * stamped on submission, a single low-frequency reaper expires the queue head when the deadline
 * passes, and {@link #beforeExecute} enforces the exact deadline at dequeue time. Only when a
 * backlog actually exists is the reaper thread started.</p>
 *
 * @author Tang
 */
public final class QueueTimeoutExecutor extends ThreadPoolExecutor {

    private static final Log LOG = LogFactory.getLog(QueueTimeoutExecutor.class);
    private static final long REAPER_INTERVAL_MILLIS = 10L;

    /**
     * A task that can answer its own client when its queue wait expires.
     */
    public interface TimedTask extends Runnable {
        /**
         * Called at most once when the task is removed from the queue after its deadline.
         * The task must never execute its business logic after this callback.
         */
        void onQueueTimeout();
    }

    private final long timeoutNanos;
    private volatile ScheduledThreadPoolExecutor reaper;

    /**
     * Creates a fixed-size pool with a bounded queue and an optional queue wait deadline.
     * @param threads maximum number of concurrent business threads
     * @param queueCapacity bounded queue capacity
     * @param queueTimeoutMillis maximum queue wait in milliseconds; {@code 0} disables expiry
     * @param factory factory for business threads
     */
    public QueueTimeoutExecutor(int threads, int queueCapacity, long queueTimeoutMillis,
                                ThreadFactory factory) {
        super(threads, threads, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(Math.max(1, queueCapacity)), factory, new AbortPolicy());
        this.timeoutNanos = TimeUnit.MILLISECONDS.toNanos(Math.max(0L, queueTimeoutMillis));
    }

    @Override
    public void execute(Runnable command) {
        if (timeoutNanos <= 0 || !(command instanceof TimedTask timed)) {
            super.execute(command);
            return;
        }
        super.execute(new TimedEntry(timed, System.nanoTime()));
        if (!isShutdown() && !getQueue().isEmpty()) {
            startReaperIfNeeded();
        }
    }

    @Override
    protected void beforeExecute(Thread t, Runnable r) {
        if (r instanceof TimedEntry entry && timeoutNanos > 0
                && System.nanoTime() - entry.enqueueNanos >= timeoutNanos) {
            expire(entry);
        }
    }

    @Override
    public void shutdown() {
        super.shutdown();
        stopReaper();
    }

    @Override
    public List<Runnable> shutdownNow() {
        List<Runnable> tasks = super.shutdownNow();
        stopReaper();
        return tasks;
    }

    private void startReaperIfNeeded() {
        if (reaper != null) {
            return;
        }
        synchronized (this) {
            if (reaper == null && !isShutdown()) {
                ScheduledThreadPoolExecutor executor = new ScheduledThreadPoolExecutor(1, runnable -> {
                    Thread thread = new Thread(runnable, "tenon-queue-reaper");
                    thread.setDaemon(true);
                    return thread;
                });
                executor.setRemoveOnCancelPolicy(true);
                executor.scheduleWithFixedDelay(this::sweepExpired,
                        REAPER_INTERVAL_MILLIS, REAPER_INTERVAL_MILLIS, TimeUnit.MILLISECONDS);
                reaper = executor;
            }
        }
    }

    private void stopReaper() {
        ScheduledThreadPoolExecutor executor = reaper;
        if (executor != null) {
            executor.shutdownNow();
            reaper = null;
        }
    }

    /**
     * Scans the FIFO queue head only: later entries cannot have an earlier deadline.
     */
    private void sweepExpired() {
        try {
            long now = System.nanoTime();
            BlockingQueue<Runnable> queue = getQueue();
            while (true) {
                Runnable head = queue.peek();
                if (!(head instanceof TimedEntry entry)
                        || now - entry.enqueueNanos < timeoutNanos
                        || !expire(entry)) {
                    return;
                }
            }
        } catch (Throwable t) {
            // A throwing scheduled task would be silently suppressed by ScheduledThreadPoolExecutor.
            LOG.error("Queue timeout reaper failed", t);
        }
    }

    /**
     * Atomically claims expiration so the reaper and the worker respond at most once.
     * @param entry the timed entry
     * @return true if this caller claimed expiration
     */
    private boolean expire(TimedEntry entry) {
        if (!entry.expired.compareAndSet(false, true)) {
            return false;
        }
        getQueue().remove(entry);
        try {
            entry.delegate.onQueueTimeout();
        } catch (Throwable t) {
            LOG.error("Failed to answer queue timeout request", t);
        }
        return true;
    }

    private static final class TimedEntry implements Runnable {

        private final TimedTask delegate;
        private final long enqueueNanos;
        private final AtomicBoolean expired = new AtomicBoolean();

        private TimedEntry(TimedTask delegate, long enqueueNanos) {
            this.delegate = delegate;
            this.enqueueNanos = enqueueNanos;
        }

        @Override
        public void run() {
            if (!expired.get()) {
                delegate.run();
            }
        }
    }
}
