package com.example.tasktracker;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.example.tasktracker.Dtos.*;

@Service
public class AuthService {
    private final AppUserRepository users;
    private final AuthSessionRepository sessions;
    private final PasswordEncoder passwords;
    private final long sessionHours;
    private final SecureRandom random = new SecureRandom();
    private final String dummyHash;

    public AuthService(AppUserRepository users, AuthSessionRepository sessions, PasswordEncoder passwords,
                       @Value("${app.session-hours:24}") long sessionHours) {
        this.users = users; this.sessions = sessions; this.passwords = passwords; this.sessionHours = sessionHours;
        this.dummyHash = passwords.encode("dummy-password-for-timing");
        if (sessionHours <= 0) throw new IllegalArgumentException("Session duration must be positive");
    }

    static String normalizeEmail(String email) { return email.strip().toLowerCase(Locale.ROOT); }

    @Transactional
    public UserView register(Register request) {
        String email = normalizeEmail(request.email());
        checkPasswordLength(request.password());
        if (users.findByEmail(email).isPresent()) throw ApiException.conflict("Email is already registered");
        AppUser user = new AppUser();
        user.email = email; user.displayName = request.displayName().strip();
        user.passwordHash = passwords.encode(request.password());
        return UserView.of(users.saveAndFlush(user));
    }

    @Transactional
    public LoginResponse login(Login request) {
        checkPasswordLength(request.password());
        AppUser user = users.findByEmail(normalizeEmail(request.email())).orElse(null);
        boolean valid = passwords.matches(request.password(), user == null ? dummyHash : user.passwordHash);
        if (!valid || user == null) throw ApiException.unauthorized();
        byte[] bytes = new byte[32]; random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        AuthSession session = new AuthSession(); session.tokenHash = hash(token); session.userId = user.id;
        session.expiresAt = Instant.now().plus(Duration.ofHours(sessionHours));
        sessions.save(session);
        return new LoginResponse(token, "Bearer", session.expiresAt, UserView.of(user));
    }

    @Transactional(readOnly = true)
    public Optional<Long> authenticate(String token) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) return Optional.empty();
        return sessions.findById(hash(token)).filter(s -> s.expiresAt.isAfter(Instant.now())).map(s -> s.userId);
    }

    @Transactional
    public void logout(String token) { sessions.deleteById(hash(token)); }

    @Scheduled(fixedDelay = 3600000, initialDelay = 3600000)
    @Transactional
    public void purgeExpiredSessions() { sessions.deleteByExpiresAtBefore(Instant.now()); }

    @Transactional(readOnly = true)
    public UserView profile(Long id) { return UserView.of(findUser(id)); }

    @Transactional
    public UserView update(Long id, ProfileUpdate request) {
        AppUser user = findUser(id); user.displayName = request.displayName().strip(); return UserView.of(user);
    }

    private AppUser findUser(Long id) { return users.findById(id).orElseThrow(() -> ApiException.notFound("User")); }
    private void checkPasswordLength(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) throw ApiException.bad("Password must not exceed 72 UTF-8 bytes");
    }
    private static String hash(String token) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
