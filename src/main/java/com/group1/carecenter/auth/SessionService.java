package com.group1.carecenter.auth;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
public class SessionService {
    public record Identity(String username, String role, Instant expiresAt) {}
    public record Login(String token, String username, String role, Instant expiresAt) {}
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final Map<String, String> hashes;
    private final Map<String, Identity> sessions = new ConcurrentHashMap<>();

    public SessionService(@Value("${care.admin-password}") String adminPassword,
                          @Value("${care.nurse-password}") String nursePassword) {
        if (adminPassword.length() < 10 || nursePassword.length() < 10) {
            throw new IllegalStateException("Configure both CARE passwords with at least 10 characters");
        }
        hashes = Map.of("admin", encoder.encode(adminPassword), "nurse", encoder.encode(nursePassword));
    }

    public Login login(String username, String password) {
        String hash = hashes.get(username == null ? "" : username);
        if (hash == null || password == null || password.length() > 72 || !encoder.matches(password, hash)) {
            throw new ResponseStatusException(UNAUTHORIZED, "Invalid credentials");
        }
        Instant now = Instant.now();
        sessions.entrySet().removeIf(e -> !e.getValue().expiresAt().isAfter(now));
        if (sessions.size() >= 1000) throw new ResponseStatusException(TOO_MANY_REQUESTS, "Session limit reached");
        String role = username.equals("admin") ? "ADMIN" : "NURSE";
        String token = UUID.randomUUID().toString() + UUID.randomUUID();
        Identity identity = new Identity(username, role, now.plusSeconds(3600));
        sessions.put(token, identity);
        return new Login(token, username, role, identity.expiresAt());
    }

    public Identity require(String token) {
        Identity identity = sessions.get(token == null ? "" : token);
        if (identity == null || !identity.expiresAt().isAfter(Instant.now())) {
            if (token != null) sessions.remove(token);
            throw new ResponseStatusException(UNAUTHORIZED, "Session expired");
        }
        return identity;
    }

    public void logout(String token) { if (token != null) sessions.remove(token); }
}
