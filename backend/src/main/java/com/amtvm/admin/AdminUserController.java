package com.amtvm.admin;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrator account-approval endpoints. The security chain already requires
 * ROLE_ADMIN for every path under /api/admin/**.
 */
@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    public List<AdminUserView> list(@RequestParam(required = false) String status) {
        return adminUserService.list(status);
    }

    @PostMapping("/{id}/approve")
    public AdminUserView approve(@PathVariable Long id,
                                 @AuthenticationPrincipal UserDetails principal) {
        return adminUserService.approve(id, principal.getUsername());
    }

    @PostMapping("/{id}/reject")
    public AdminUserView reject(@PathVariable Long id,
                                @AuthenticationPrincipal UserDetails principal) {
        return adminUserService.reject(id, principal.getUsername());
    }
}
