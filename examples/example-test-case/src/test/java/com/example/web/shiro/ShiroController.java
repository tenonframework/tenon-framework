package com.example.web.shiro;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import org.apache.shiro.SecurityUtils;
import org.apache.shiro.authc.AuthenticationException;
import org.apache.shiro.authc.UsernamePasswordToken;
import org.apache.shiro.subject.Subject;
import org.tenonframework.web.Response;
import org.tenonframework.web.mark.Controller;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Test-only controller exercising login, subject visibility and the configured Shiro chains.
 *
 * @author Tang
 */
@Controller
@Path("/shiro")
public class ShiroController {

    /**
     * Authenticates against the YAML realm using the subject bound by the Shiro interceptor.
     * @param form the credentials
     * @param response the response used to report invalid credentials
     * @return the login result
     */
    @POST
    @Path("/login")
    public Map<String, Object> login(LoginForm form, Response response) {
        if (form == null || form.username == null || form.password == null) {
            response.status(400);
            return Collections.singletonMap("error", "missing credentials");
        }
        Subject subject = SecurityUtils.getSubject();
        try {
            subject.login(new UsernamePasswordToken(form.username, form.password));
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("status", "ok");
            result.put("principal", String.valueOf(subject.getPrincipal()));
            return result;
        } catch (AuthenticationException e) {
            response.status(401);
            return Collections.singletonMap("error", "invalid credentials");
        }
    }

    /** @return the anonymous payload */
    @GET
    @Path("/public")
    public Map<String, Object> publicInfo() {
        return Collections.singletonMap("path", "public");
    }

    /** @return the authenticated principal, proving the subject is visible on the business thread */
    @GET
    @Path("/secure")
    public Map<String, Object> secure() {
        return Collections.singletonMap("principal",
                String.valueOf(SecurityUtils.getSubject().getPrincipal()));
    }

    /** @return the admin payload */
    @GET
    @Path("/admin")
    public Map<String, Object> admin() {
        return Collections.singletonMap("path", "admin");
    }

    /** @return the permission payload */
    @GET
    @Path("/perms")
    public Map<String, Object> perms() {
        return Collections.singletonMap("path", "perms");
    }

    /** @return the logout payload, after the chain has logged the subject out */
    @GET
    @Path("/logout")
    public Map<String, Object> logout() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("path", "logout");
        result.put("authenticated", SecurityUtils.getSubject().isAuthenticated());
        return result;
    }

    /**
     * JSON body for the login endpoint.
     *
     * @author Tang
     */
    public static final class LoginForm {

        /** The username. */
        public String username;
        /** The clear-text password. */
        public String password;

        /**
         * Creates an empty form for JSON binding.
         */
        public LoginForm() {
        }
    }
}
