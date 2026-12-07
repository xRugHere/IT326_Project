package com.bitfit.auth;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Accepts fake tokens of the form "dev:&lt;uid&gt;:&lt;email&gt;" so the back end can be run and
 * tested without Firebase, e.g. {@code Authorization: Bearer dev:uid-marcos:marcos@example.com}.
 *
 * Only active when the "firebase" profile is OFF. Anyone could make up these tokens, so the
 * deployed back end must always run with the "firebase" profile.
 */
@Component
@Profile("!firebase")
public class DevTokenVerifier implements TokenVerifier {

    private static final String PREFIX = "dev:";

    @Override
    public AuthenticatedUser verify(String token) {
        if (token == null || !token.startsWith(PREFIX)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid login token");
        }
        String[] parts = token.substring(PREFIX.length()).split(":", 2);
        if (parts.length != 2 || parts[0].isBlank() || !parts[1].contains("@")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid login token");
        }
        return new AuthenticatedUser(parts[0].trim(), parts[1].trim());
    }
}
