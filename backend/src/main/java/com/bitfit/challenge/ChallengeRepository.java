package com.bitfit.challenge;

import java.util.List;
import java.util.Optional;

import com.bitfit.model.Challenge;

/**
 * REPOSITORY layer: the only place that reads or writes challenges.
 * {@link FirestoreChallengeRepository} in production, {@link InMemoryChallengeRepository} for local runs and tests
 */
public interface ChallengeRepository {

    /** inserts or replaces the challenge and returns it */
    Challenge save(Challenge challenge);

    Optional<Challenge> findById(String challengeId);

    /** every challenge this account sent, any status */
    List<Challenge> findBySender(String accountId);

    /** every challenge sent to this account, any status */
    List<Challenge> findByRecipient(String accountId);
}
