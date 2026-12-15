package com.taskflow;

/** Explicit API DTO: password hashes are never serialized. */
public record UserView(Long id, String fullName, String email, User.Role role) {
    public static UserView from(User user) {
        return new UserView(user.id, user.fullName, user.email, user.role);
    }
}
