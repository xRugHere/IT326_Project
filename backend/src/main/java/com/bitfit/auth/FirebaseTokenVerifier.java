package com.bitfit.auth;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.bitfit.exception.UnauthorizedException;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;

/**
 * Verifies the Firebase ID token the website gets after Google sign-in
 * ({@code await auth.currentUser.getIdToken()} in the front end). Active with the "firebase" profile.
 */
@Component
@Profile("firebase")
public class FirebaseTokenVerifier implements TokenVerifier {

    private final FirebaseAuth firebaseAuth;

    public FirebaseTokenVerifier(FirebaseApp firebaseApp) {
        this.firebaseAuth = FirebaseAuth.getInstance(firebaseApp);
    }

    @Override
    public AuthenticatedUser verify(String token) {
        try {
            FirebaseToken decoded = firebaseAuth.verifyIdToken(token);
            return new AuthenticatedUser(decoded.getUid(), decoded.getEmail());
        } catch (FirebaseAuthException | IllegalArgumentException e) {
            throw new UnauthorizedException("Invalid or expired login token");
        }
    }
}
