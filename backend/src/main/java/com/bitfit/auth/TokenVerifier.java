package com.bitfit.auth;

/**
 * Checks a login token and says who it belongs to. Handlers depend on this interface, not on
 * Firebase: {@link FirebaseTokenVerifier} with the "firebase" profile, {@link DevTokenVerifier}
 * for local runs and tests.
 */
public interface TokenVerifier {

    /** Returns the user for a valid token, or throws a 401 ResponseStatusException. */
    AuthenticatedUser verify(String token);
}
