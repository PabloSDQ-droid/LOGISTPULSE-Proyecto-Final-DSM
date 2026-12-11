package com.logistpulse.lab.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UrlPathHelper;

public final class ActuatorSecurityFilter extends OncePerRequestFilter {

    private static final Set<String> PUBLIC_HEALTH_PATHS = Set.of(
            "/actuator/health",
            "/actuator/health/liveness",
            "/actuator/health/readiness"
    );

    private final ApiKeyRegistry keys;

    public ActuatorSecurityFilter(ApiKeyRegistry keys) {
        this.keys = keys;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain
    ) throws ServletException, IOException {
        response.setHeader("Cache-Control", "no-store");

        String path = UrlPathHelper.defaultInstance.getPathWithinApplication(request);
        boolean readRequest = "GET".equals(request.getMethod())
                || "HEAD".equals(request.getMethod());

        if (readRequest && PUBLIC_HEALTH_PATHS.contains(path)) {
            chain.doFilter(request, response);
            return;
        }

        var client = keys.authenticate(request.getHeader(ApiKeyFilter.HEADER));

        if (client.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setHeader("WWW-Authenticate", "ApiKey realm=\"logistpulse\"");
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write("{\"code\":\"UNAUTHORIZED\"}");
            return;
        }

        if (!client.get().can(ApiKeyRegistry.scopeFor(request.getMethod()))) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write("{\"code\":\"FORBIDDEN\"}");
            return;
        }

        chain.doFilter(request, response);
    }
}