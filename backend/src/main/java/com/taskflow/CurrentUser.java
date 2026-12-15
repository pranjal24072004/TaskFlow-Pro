package com.taskflow;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class CurrentUser {
    private final UserRepo users;

    public CurrentUser(UserRepo users) { this.users = users; }

    public User get(Authentication auth) {
        return users.findByEmail(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    public static void requireAdmin(User user) {
        if (user.role != User.Role.ADMIN)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator access required");
    }

    public static boolean isLeader(User user) {
        return user.role == User.Role.ADMIN || user.role == User.Role.MANAGER;
    }
}
