package org.tenonframework.web.pipeline;

import io.netty.channel.ChannelPipeline;

import java.util.concurrent.ExecutorService;

/**
 * Extension point for contributing Netty handlers to every newly accepted channel.
 *
 * <p>Implementations are discovered from the application context as beans and invoked in
 * ascending {@link #order()} order, after the shared HTTP codec, aggregator and chunked
 * writer but before {@code HttpHandler}. A customizer may therefore intercept protocol
 * upgrades (for example WebSocket handshakes) while ordinary HTTP requests still reach
 * the MVC layer unchanged.</p>
 *
 * <p>The business executor is supplied so long-running callbacks can be dispatched off
 * the Netty event loop, consistent with the rest of the web layer. Customizers must be
 * thread safe: a single instance handles channels from every worker thread.</p>
 *
 * @author Tang
 */
public interface ChannelPipelineCustomizer {

    /**
     * Adds handlers to the pipeline of a newly accepted channel.
     * @param pipeline the channel pipeline, already containing the HTTP codec, aggregator
     *                 and chunked writer
     * @param businessPool executor for offloading blocking work from the event loop
     */
    void customize(ChannelPipeline pipeline, ExecutorService businessPool);

    /**
     * Returns the invocation order. Lower values are applied first.
     * @return the order
     */
    default int order() {
        return 0;
    }
}
