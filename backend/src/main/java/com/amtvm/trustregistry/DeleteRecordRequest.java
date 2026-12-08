package com.amtvm.trustregistry;

import jakarta.validation.constraints.NotBlank;

/**
 * Password re-authentication sent with a permanent trusted-record delete.
 *
 * <p>The administrator already holds a valid token, but deleting trusted data is
 * irreversible, so the password is checked again to protect against an unattended
 * or hijacked session. The value is only compared with the stored BCrypt hash and
 * is never logged.</p>
 */
public record DeleteRecordRequest(
        @NotBlank(message = "Enter your admin password to confirm deletion.") String password) {
}
