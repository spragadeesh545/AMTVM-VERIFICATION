package com.amtvm.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import com.amtvm.auth.AuthException;
import com.amtvm.user.AccountStatus;
import com.amtvm.user.Role;
import com.amtvm.user.User;
import com.amtvm.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    @Mock private UserRepository userRepository;

    private AdminUserService service;

    @BeforeEach
    void setUp() {
        service = new AdminUserService(userRepository);
    }

    @Test
    @DisplayName("approving a pending account makes it active and records the reviewer")
    void approveActivatesAccount() {
        User admin = user(1L, "admin", AccountStatus.ACTIVE, true);
        User target = user(2L, "newuser", AccountStatus.PENDING, false);
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(userRepository.findById(2L)).thenReturn(Optional.of(target));

        AdminUserView view = service.approve(2L, "admin");

        assertEquals("ACTIVE", view.accountStatus());
        assertTrue(target.isEnabled());
        assertEquals(admin, target.getReviewedBy());
        assertNotNull(target.getReviewedAt());
        assertEquals("admin", view.reviewedBy());
    }

    @Test
    @DisplayName("rejecting an account disables it and invalidates its sessions")
    void rejectDisablesAccount() {
        User admin = user(1L, "admin", AccountStatus.ACTIVE, true);
        User target = user(2L, "newuser", AccountStatus.ACTIVE, true);
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(userRepository.findById(2L)).thenReturn(Optional.of(target));

        AdminUserView view = service.reject(2L, "admin");

        assertEquals("REJECTED", view.accountStatus());
        assertFalse(target.isEnabled());
        assertEquals(1, target.getTokenVersion());
        assertEquals(admin, target.getReviewedBy());
    }

    @Test
    @DisplayName("an administrator cannot change their own status")
    void cannotChangeOwnStatus() {
        User admin = user(1L, "admin", AccountStatus.ACTIVE, true);
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        AuthException ex = assertThrows(AuthException.class, () -> service.reject(1L, "admin"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    @DisplayName("listing by status uses the filtered repository query")
    void listByStatus() {
        User pending = user(3L, "waiting", AccountStatus.PENDING, false);
        when(userRepository.findByAccountStatusOrderByCreatedAtAsc(AccountStatus.PENDING))
                .thenReturn(List.of(pending));

        List<AdminUserView> rows = service.list("pending");

        assertEquals(1, rows.size());
        assertEquals("waiting", rows.get(0).username());
    }

    @Test
    @DisplayName("an unknown status is a clear bad request")
    void unknownStatusRejected() {
        AuthException ex = assertThrows(AuthException.class, () -> service.list("SOMETHING"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    private static User user(Long id, String username, AccountStatus status, boolean enabled) {
        User user = new User(username, username + "@example.com", "Test User", "hash");
        user.setAccountStatus(status);
        user.setEnabled(enabled);
        user.addRole(new Role("ROLE_VERIFIER"));
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
