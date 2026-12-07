package com.bitfit.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class DevTokenVerifierTest {

    private final DevTokenVerifier verifier = new DevTokenVerifier();

    @Test
    void acceptsDevTokens() {
        AuthenticatedUser user = verifier.verify("dev:uid-marcos:marcos@example.com");
        assertEquals("uid-marcos", user.uid());
        assertEquals("marcos@example.com", user.email());
    }

    @Test
    void rejectsGarbage() {
        assertStatus(HttpStatus.UNAUTHORIZED, () -> verifier.verify(null));
        assertStatus(HttpStatus.UNAUTHORIZED, () -> verifier.verify("eyJhbGciOi.real.looking.jwt"));
        assertStatus(HttpStatus.UNAUTHORIZED, () -> verifier.verify("dev:"));
        assertStatus(HttpStatus.UNAUTHORIZED, () -> verifier.verify("dev::marcos@example.com"));
        assertStatus(HttpStatus.UNAUTHORIZED, () -> verifier.verify("dev:uid-marcos:not-an-email"));
    }

    // Runs the code and checks that it fails with this HTTP status (e.g. NOT_FOUND = 404).
    private static ResponseStatusException assertStatus(HttpStatus expected, Executable code) {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, code);
        assertEquals(expected, e.getStatusCode());
        return e;
    }
}
