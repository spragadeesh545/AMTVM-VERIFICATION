package com.amtvm.auth;

import java.util.List;

import com.amtvm.user.Role;
import com.amtvm.user.User;

/**
 * Safe projection of a user. Never contains the password hash.
 */
public record UserSummary(Long id, String username, String fullName, String email, List<String> roles) {

    public static UserSummary from(User user) {
        List<String> roleNames = user.getRoles().stream()
                .map(Role::getName)
                .sorted()
                .toList();
        return new UserSummary(user.getId(), user.getUsername(), user.getFullName(), user.getEmail(), roleNames);
    }
}
