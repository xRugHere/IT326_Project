package com.bitfit.challenge;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutionException;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import com.bitfit.model.Challenge;
import com.google.api.core.ApiFuture;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;

/** stores challenges in the firestore collection "challenges" (document id = challenge id). active with the "firebase" profile */
@Repository
@Profile("firebase")
public class FirestoreChallengeRepository implements ChallengeRepository {

    private static final String CHALLENGES = "challenges";

    private final Firestore firestore;

    public FirestoreChallengeRepository(Firestore firestore) {
        this.firestore = firestore;
    }

    @Override
    public Challenge save(Challenge challenge) {
        await(firestore.collection(CHALLENGES).document(challenge.getChallengeId()).set(challenge));
        return challenge;
    }

    @Override
    public Optional<Challenge> findById(String challengeId) {
        if (challengeId == null) {
            return Optional.empty();
        }
        DocumentSnapshot snapshot = await(firestore.collection(CHALLENGES).document(challengeId).get());
        return Optional.ofNullable(snapshot.exists() ? snapshot.toObject(Challenge.class) : null);
    }

    @Override
    public List<Challenge> findBySender(String accountId) {
        return await(firestore.collection(CHALLENGES).whereEqualTo("senderId", accountId).get()).toObjects(Challenge.class);
    }

    @Override
    public List<Challenge> findByRecipient(String accountId) {
        return await(firestore.collection(CHALLENGES).whereEqualTo("recipientId", accountId).get()).toObjects(Challenge.class);
    }

    private static <T> T await(ApiFuture<T> future) {
        try {
            return future.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while talking to Firestore", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Firestore request failed", e.getCause());
        }
    }
}
