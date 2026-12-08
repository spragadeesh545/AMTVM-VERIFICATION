package com.amtvm.admin;

import java.time.LocalDateTime;
import java.util.List;

import com.amtvm.user.Role;
import com.amtvm.user.User;

/**
 * Safe projection of an account for the administrator approval screen.
 */
public record AdminUserView(Long id,
                            String username,
                            String fullName,
                            String email,
                            String accountStatus,
                            List<String> roles,
                            LocalDateTime createdAt,
                            String reviewedBy,
                            LocalDateTime reviewedAt) {

    public static AdminUserView from(User user) {
        return new AdminUserView(
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                user.getEmail(),
                user.getAccountStatus().name(),
                user.getRoles().stream().map(Role::getName).sorted().toList(),
                user.getCreatedAt(),
                user.getReviewedBy() == null ? null : user.getReviewedBy().getUsername(),
                user.getReviewedAt());
    }
}
