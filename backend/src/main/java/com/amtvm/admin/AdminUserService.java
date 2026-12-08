package com.amtvm.admin;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.amtvm.auth.AuthException;
import com.amtvm.user.AccountStatus;
import com.amtvm.user.User;
import com.amtvm.user.UserRepository;

/**
 * Administrator approval of self-registered accounts.
 *
 * <p>Administrators can approve or reject accounts, but cannot change their own
 * status. Rejecting invalidates any existing session for that account.</p>
 */
@Service
public class AdminUserService {

    private final UserRepository userRepository;

    public AdminUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<AdminUserView> list(String status) {
        List<User> users;
        if (status == null || status.isBlank()) {
            users = userRepository.findAllByOrderByCreatedAtDesc();
        } else {
            AccountStatus parsed = parseStatus(status);
            users = userRepository.findByAccountStatusOrderByCreatedAtAsc(parsed);
        }
        return users.stream().map(AdminUserView::from).toList();
    }

    @Transactional
    public AdminUserView approve(Long userId, String adminUsername) {
        User admin = requireUser(adminUsername);
        User target = requireUser(userId);
        requireNotSelf(admin, target);
        target.approve(admin, LocalDateTime.now());
        userRepository.save(target);
        return AdminUserView.from(target);
    }

    @Transactional
    public AdminUserView reject(Long userId, String adminUsername) {
        User admin = requireUser(adminUsername);
        User target = requireUser(userId);
        requireNotSelf(admin, target);
        target.reject(admin, LocalDateTime.now());
        userRepository.save(target);
        return AdminUserView.from(target);
    }

    private void requireNotSelf(User admin, User target) {
        if (admin.getId().equals(target.getId())) {
            throw new AuthException(HttpStatus.BAD_REQUEST,
                    "You cannot change your own account status.");
        }
    }

    private AccountStatus parseStatus(String status) {
        try {
            return AccountStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new AuthException(HttpStatus.BAD_REQUEST,
                    "Unknown account status. Use PENDING, ACTIVE or REJECTED.");
        }
    }

    private User requireUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Account " + id + " was not found."));
    }

    private User requireUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("No user with username: " + username));
    }
}
