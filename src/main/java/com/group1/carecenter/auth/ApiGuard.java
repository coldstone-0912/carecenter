package com.group1.carecenter.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Component
public class ApiGuard implements HandlerInterceptor {
    @java.lang.annotation.Target({java.lang.annotation.ElementType.METHOD, java.lang.annotation.ElementType.TYPE})
    @java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.RUNTIME)
    public @interface AdminOnly {}
    private final SessionService sessions;
    public ApiGuard(SessionService sessions) { this.sessions = sessions; }

    public static String token(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        return header != null && header.startsWith("Bearer ") ? header.substring(7) : null;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        response.setHeader("Cache-Control", "no-store");
        if (request.getRequestURI().equals(request.getContextPath() + "/api/login") && request.getMethod().equals("POST")) return true;
        SessionService.Identity identity = sessions.require(token(request));
        if (handler instanceof HandlerMethod method &&
            (method.hasMethodAnnotation(AdminOnly.class) || method.getBeanType().isAnnotationPresent(AdminOnly.class)) &&
            !identity.role().equals("ADMIN")) {
            throw new ResponseStatusException(FORBIDDEN, "Administrator role required");
        }
        request.setAttribute("identity", identity);
        return true;
    }

    @Configuration
    public static class WebConfig implements WebMvcConfigurer {
        private final ApiGuard guard;
        public WebConfig(ApiGuard guard) { this.guard = guard; }
        @Override public void addInterceptors(InterceptorRegistry registry) {
            registry.addInterceptor(guard).addPathPatterns("/api/**");
        }
    }
}
