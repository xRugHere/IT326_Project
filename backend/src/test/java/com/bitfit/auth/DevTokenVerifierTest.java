package com.bitfit.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.bitfit.exception.UnauthorizedException;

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
        assertThrows(UnauthorizedException.class, () -> verifier.verify(null));
        assertThrows(UnauthorizedException.class, () -> verifier.verify("eyJhbGciOi.real.looking.jwt"));
        assertThrows(UnauthorizedException.class, () -> verifier.verify("dev:"));
        assertThrows(UnauthorizedException.class, () -> verifier.verify("dev::marcos@example.com"));
        assertThrows(UnauthorizedException.class, () -> verifier.verify("dev:uid-marcos:not-an-email"));
    }
}