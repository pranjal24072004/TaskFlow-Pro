package com.taskflow;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/admin/users")
public class AdminController {
    private final UserRepo users;
    private final CurrentUser current;

    public AdminController(UserRepo users, CurrentUser current) {
        this.users = users;
        this.current = current;
    }

    public record RoleInput(@NotNull User.Role role) {}

    @GetMapping
    public List<UserView> list(Authentication auth) {
        CurrentUser.requireAdmin(current.get(auth));
        return users.findAll().stream().sorted(Comparator.comparing(u -> u.email))
                .map(UserView::from).toList();
    }

    @PutMapping("/{id}/role")
    public UserView changeRole(@PathVariable Long id, @Valid @RequestBody RoleInput input, Authentication auth) {
        CurrentUser.requireAdmin(current.get(auth));
        User user = users.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (input.role() == User.Role.ADMIN || user.role == User.Role.ADMIN)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator roles cannot be changed here");
        user.role = input.role();
        return UserView.from(users.save(user));
    }
}
