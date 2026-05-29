package com.dvelupmint.app.controller;

import com.dvelupmint.app.model.User;
import com.dvelupmint.app.payload.RegisterRequest;
import com.dvelupmint.app.repository.UserRepository;
import com.dvelupmint.app.security.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UserRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    // Simple in-memory rate limiting store (identifier -> count)
    // NOTE: This is a basic, per-instance limiter intended to mitigate brute-force attacks
    // in this training application. It is not suitable as-is for production use.
    private final Map<String, Integer> loginAttemptCounter = new ConcurrentHashMap<>();
    private final Map<String, Integer> registerAttemptCounter = new ConcurrentHashMap<>();

    private static final int MAX_LOGIN_ATTEMPTS = 10;
    private static final int MAX_REGISTER_ATTEMPTS = 25;

    // Constructor-based injection of dependencies (repository, encoder, and JWT)
    @Autowired
    public AuthController(UserRepository userRepo, PasswordEncoder encoder, JwtUtil jwtUtil) {
        this.userRepo = userRepo;
        this.passwordEncoder = encoder;
        this.jwtUtil = jwtUtil;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody RegisterRequest request, @RequestHeader(value = "X-Forwarded-For", required = false) String xff, @RequestHeader(value = "X-Real-IP", required = false) String xri, @RequestHeader(value = "Remote-Addr", required = false) String remoteAddr) {
        String key = resolveClientKey(xff, xri, remoteAddr);
        int attempts = registerAttemptCounter.getOrDefault(key, 0);
        if (attempts >= MAX_REGISTER_ATTEMPTS) {
            return ResponseEntity.status(429).body("Too many registration attempts. Please try again later.");
        }
        registerAttemptCounter.put(key, attempts + 1);

        if (userRepo.findByEmail(request.getEmail()).isPresent()) {
            return ResponseEntity.badRequest().body(
                    Map.of("error", "EMAIL_IN_USE", "message", "Email already in use"));
        }

        if (userRepo.findByUsername(request.getUsername()).isPresent()) {
            return ResponseEntity.badRequest().body("Username already in use");
        }

        User user = new User();
        user.setEmail(request.getEmail());
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        // Ignore client-supplied role and assign safe default for self-registration
        user.setRole("USER");

        userRepo.save(user);
        return ResponseEntity.ok("User registered");

    }

    @Autowired
    private AuthenticationManager authenticationManager;

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> credentials, @RequestHeader(value = "X-Forwarded-For", required = false) String xff, @RequestHeader(value = "X-Real-IP", required = false) String xri, @RequestHeader(value = "Remote-Addr", required = false) String remoteAddr) {
        String key = resolveClientKey(xff, xri, remoteAddr);
        int attempts = loginAttemptCounter.getOrDefault(key, 0);
        if (attempts >= MAX_LOGIN_ATTEMPTS) {
            return ResponseEntity.status(429).body("Too many login attempts. Please try again later.");
        }
        loginAttemptCounter.put(key, attempts + 1);

        String identifier = credentials.get("identifier");
        String password = credentials.get("password");

        // Check if identifier is an email (crude check)
        boolean isEmail = identifier.contains("@");

        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            isEmail ? identifier
                                    : userRepo.findByUsername(identifier)
                                            .orElseThrow(() -> new RuntimeException("User not found"))
                                            .getEmail(), // Convert username to email for auth
                            password));

            UserDetails userDetails = (UserDetails) authentication.getPrincipal();
            User dbUser = userRepo.findByEmail(userDetails.getUsername()).orElseThrow();

            Map<String, Object> claims = new HashMap<>();
            claims.put("role", dbUser.getRole());
            claims.put("username", dbUser.getUsername());
            String token = jwtUtil.generateTokenWithClaims(claims, dbUser.getEmail());

            return ResponseEntity.ok(Map.of("token", token));
        } catch (Exception e) {
            return ResponseEntity.status(401).body("Invalid credentials");
        }
    }

    private String resolveClientKey(String xff, String xri, String remoteAddr) {
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        if (xri != null && !xri.isBlank()) {
            return xri.trim();
        }
        if (remoteAddr != null && !remoteAddr.isBlank()) {
            return remoteAddr.trim();
        }
        return "unknown";
    }
}
