package com.bitfit.auth;

/** The signed-in user a verified login token belongs to. */
public record AuthenticatedUser(String uid, String email) {
}
