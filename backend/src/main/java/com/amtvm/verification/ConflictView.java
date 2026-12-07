package com.amtvm.verification;

/**
 * One contradiction reported to the client.
 */
public record ConflictView(String field, String severity, String message) {
}
