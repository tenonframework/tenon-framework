package com.example.shiro.beanconfig;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import org.tenonframework.web.mark.Controller;

import java.util.Collections;
import java.util.Map;

/**
 * Test-only controller for the programmatic Shiro configuration.
 *
 * @author Tang
 */
@Controller
@Path("/bean")
public class BeanController {

    /** @return the anonymous payload */
    @GET
    @Path("/public")
    public Map<String, Object> publicInfo() {
        return Collections.singletonMap("path", "bean-public");
    }

    /** @return the protected payload */
    @GET
    @Path("/secure")
    public Map<String, Object> secure() {
        return Collections.singletonMap("path", "bean-secure");
    }
}
