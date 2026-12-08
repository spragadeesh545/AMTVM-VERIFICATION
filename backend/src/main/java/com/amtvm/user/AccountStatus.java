package com.amtvm.user;

/**
 * Lifecycle of a self-registered account.
 *
 * <p>Seeded accounts are ACTIVE. A public signup starts as PENDING and cannot
 * sign in until an administrator approves it. REJECTED accounts stay disabled.</p>
 */
public enum AccountStatus {
    PENDING,
    ACTIVE,
    REJECTED
}
