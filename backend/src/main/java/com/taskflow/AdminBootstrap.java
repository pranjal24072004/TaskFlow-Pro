package com.taskflow;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Optional administrator bootstrap for a new installation. Never upgrades existing accounts. */
@Component
public class AdminBootstrap implements CommandLineRunner {
    private final UserRepo users;
    private final PasswordEncoder encoder;
    private final String email;
    private final String password;

    public AdminBootstrap(UserRepo users, PasswordEncoder encoder,
                          @Value("${app.admin-email:}") String email,
                          @Value("${app.admin-password:}") String password) {
        this.users = users;
        this.encoder = encoder;
        this.email = email;
        this.password = password;
    }

    @Override public void run(String... args) {
        if (email.isBlank() && password.isBlank()) return;
        if (email.isBlank() || password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new IllegalStateException("Set both ADMIN_EMAIL and ADMIN_PASSWORD (at least 12 characters and at most 72 UTF-8 bytes)");
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        if (!normalized.contains("@") || normalized.length() > 255)
            throw new IllegalStateException("Use a valid administrator email address");
        var existing = users.findByEmail(normalized);
        if (existing.isPresent()) {
            if (existing.get().role != User.Role.ADMIN)
                throw new IllegalStateException("Choose an unused email for the initial administrator");
            return; // Never reset an existing administrator's password on restart.
        }
        User admin = new User();
        admin.email = normalized;
        admin.fullName = "Workspace Administrator";
        admin.passwordHash = encoder.encode(password);
        admin.role = User.Role.ADMIN;
        users.save(admin);
    }
}
