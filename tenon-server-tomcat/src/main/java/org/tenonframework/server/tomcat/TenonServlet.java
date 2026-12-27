package org.tenonframework.server.tomcat;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.tenonframework.server.RequestDispatcher;

import java.io.IOException;

/**
 * Servlet entry point that bridges Tomcat requests to the shared {@link RequestDispatcher}.
 *
 * <p>Execution stays on the container's servlet worker thread, so no async context is needed.</p>
 *
 * @author Tang
 */
public final class TenonServlet extends HttpServlet {

    private final RequestDispatcher dispatcher;
    private final int maxRequestSize;

    /**
     * Creates the servlet.
     * @param dispatcher the shared MVC dispatcher
     * @param maxRequestSize the maximum accepted request body size in bytes
     */
    public TenonServlet(RequestDispatcher dispatcher, int maxRequestSize) {
        this.dispatcher = dispatcher;
        this.maxRequestSize = maxRequestSize;
    }

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        dispatcher.handle(new TomcatExchange(req, resp, maxRequestSize));
    }
}
