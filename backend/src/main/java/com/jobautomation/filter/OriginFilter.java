package com.jobautomation.filter;

import java.io.IOException;
import java.util.regex.Pattern;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * There is no login, so this stops other web pages in your browser from using the app.
 * Host must be this computer (stops DNS rebinding). Origin, when the browser sends one, must be this app (stops CSRF).
 */
@Component
class OriginFilter extends OncePerRequestFilter {

    private static final Pattern LOCAL_HOST = Pattern.compile("(localhost|127\\.0\\.0\\.1)(:\\d+)?");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String host = request.getHeader("Host");
        String origin = request.getHeader("Origin");
        boolean allowed = host != null && LOCAL_HOST.matcher(host).matches()
                && (origin == null || origin.equals("http://" + host));
        if (!allowed) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "request from another site");
            return;
        }
        chain.doFilter(request, response);
    }
}
