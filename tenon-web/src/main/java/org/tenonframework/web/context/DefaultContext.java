package org.tenonframework.web.context;

import org.tenonframework.web.Context;
import org.tenonframework.web.Request;
import org.tenonframework.web.Response;

/**
 * Default {@link Context} implementation holding a request and a response.
 *
 * @author Tang
 */
public final class DefaultContext implements Context {

    private final Request request;
    private final Response response;

    /**
     * Creates a new DefaultContext.
     * @param request the request
     * @param response the response
     */
    public DefaultContext(Request request, Response response) {
        this.request = request;
        this.response = response;
    }

    /**
     * Returns the current request.
     * @return the request
     */
    @Override
    public Request request() {
        return request;
    }

    /**
     * Returns the current response.
     * @return the response
     */
    @Override
    public Response response() {
        return response;
    }
}
