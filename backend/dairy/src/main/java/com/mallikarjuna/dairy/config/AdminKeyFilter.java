package com.mallikarjuna.dairy.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class AdminKeyFilter extends OncePerRequestFilter {

    private final String adminKey;
    private final String frontendUrl;

    public AdminKeyFilter(@Value("${app.admin.key:}") String adminKey,
            @Value("${app.frontend.url:http://localhost:5173}") String frontendUrl) {
        this.adminKey = adminKey;
        this.frontendUrl = frontendUrl;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
            HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String path = request.getServletPath() + (request.getPathInfo() == null ? "" : request.getPathInfo());
        String method = request.getMethod();
boolean publicCall = method.equals("OPTIONS")

        // Public website pages and frontend assets
        || path.equals("/")
        || path.equals("/index.html")
        || path.equals("/favicon.ico")
        || path.startsWith("/assets/")
        || path.startsWith("/static/")

        // Public APIs
        || path.startsWith("/api/ai/")
        || path.startsWith("/api/bookings/customer/")
        || (method.equals("POST") && path.equals("/api/bookings"))
        || ((method.equals("GET") || method.equals("HEAD"))
                && path.startsWith("/api/products"));
     

        String given = request.getHeader("X-Admin-Key");

        if (!publicCall && (adminKey.isBlank() || given == null || !MessageDigest.isEqual(
                adminKey.getBytes(StandardCharsets.UTF_8), given.getBytes(StandardCharsets.UTF_8)))) {
            response.setHeader("Access-Control-Allow-Origin", frontendUrl);
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        chain.doFilter(request, response);
    }
}
