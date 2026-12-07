package com.bitfit.challenge;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import com.bitfit.model.Challenge;

/** keeps challenges in memory for local runs and tests (when the "firebase" profile is off) */
@Repository
@Profile("!firebase")
public class InMemoryChallengeRepository implements ChallengeRepository {

    private final Map<String, Challenge> challenges = new ConcurrentHashMap<>();

    @Override
    public Challenge save(Challenge challenge) {
        challenges.put(challenge.getChallengeId(), challenge);
        return challenge;
    }

    @Override
    public Optional<Challenge> findById(String challengeId) {
        return challengeId == null ? Optional.empty() : Optional.ofNullable(challenges.get(challengeId));
    }

    @Override
    public List<Challenge> findBySender(String accountId) {
        return challenges.values().stream().filter(c -> c.getSenderId().equals(accountId)).toList();
    }

    @Override
    public List<Challenge> findByRecipient(String accountId) {
        return challenges.values().stream().filter(c -> c.getRecipientId().equals(accountId)).toList();
    }
}
