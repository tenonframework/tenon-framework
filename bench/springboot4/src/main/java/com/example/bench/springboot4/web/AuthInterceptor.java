package com.example.bench.springboot4.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;

/**
 * Equivalent of Tenon example-mvc's AuthInterceptor (order 20).
 *
 * @author Tang
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws java.io.IOException {
        InterceptorTrace.add(request, "auth.before");
        String token = request.getHeader("X-Auth-Token");
        if (token == null || token.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json; charset=UTF-8");
            response.getWriter().write("{\"error\":\"unauthorized\"}");
            return false;
        }
        return true;
    }

    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response,
                           Object handler, org.springframework.web.servlet.ModelAndView modelAndView) {
        InterceptorTrace.add(request, "auth.after");
        response.setHeader("X-Auth", "passed");
        InterceptorTrace.add(request, "auth.final");
        response.setHeader("X-Interceptor-Trace", InterceptorTrace.text(request));
    }
}
