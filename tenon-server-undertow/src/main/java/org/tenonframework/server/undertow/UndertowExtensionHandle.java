package org.tenonframework.server.undertow;

import io.undertow.Undertow;
import io.undertow.server.HttpHandler;
import org.tenonframework.server.ServerOptions;
import org.xnio.XnioWorker;

/**
 * Lifecycle handle passed to optional {@code undertow} {@link org.tenonframework.server.ServerExtension}s.
 *
 * <p>Extensions can inspect the container settings, wrap the root request handler (for example to
 * intercept HTTP upgrade requests before the MVC dispatcher) and share an {@link XnioWorker} with
 * an embedded JSR-356 container.</p>
 *
 * @author Tang
 */
public interface UndertowExtensionHandle {

    /** @return the Undertow builder before the handler is attached */
    Undertow.Builder builder();

    /** @return the base HTTP handler executing the Tenon MVC dispatcher on container threads */
    HttpHandler httpHandler();

    /** @param handler the handler that replaces the root handler, wrapping {@link #httpHandler()} */
    void setRootHandler(HttpHandler handler);

    /** @param worker the XNIO worker shared with the Undertow listener */
    void setWorker(XnioWorker worker);

    /** @return the configured XNIO IO thread count */
    int ioThreads();

    /** @return the configured worker thread count */
    int workerThreads();

    /** @return the configured buffer size in bytes */
    int bufferSize();

    /** @return the maximum multipart request size in bytes */
    int maxRequestSize();

    /** @return the resolved server options */
    ServerOptions options();
}
