package com.bitfit.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class ChallengeTest {

    private Challenge pendingChallenge;

    @BeforeEach
    void setUp() {
        // 60 seconds (60,000 ms) offset in the future
        pendingChallenge = new Challenge(
                "chg-1",
                "user-sender",
                "user-recipient",
                "wrk-101",
                60_000L,
                50
        );
    }

    @Test
    void defaultConstructor_initializesPendingWithNullWinner() {
        Challenge c = new Challenge();
        assertEquals(ChallengeStatus.PENDING, c.getStatus());
        assertNull(c.getWinnerId());
    }

    @Test
    void constructor_setsFieldsAndMillisecondOffsetDeadline() {
        long beforeMs = Instant.now().toEpochMilli();
        Challenge c = new Challenge("chg-2", "u1", "u2", "w1", 5_000L, 25);
        long afterMs = Instant.now().toEpochMilli();

        assertEquals("chg-2", c.getChallengeId());
        assertEquals("u1", c.getSenderId());
        assertEquals("u2", c.getRecipientId());
        assertEquals("w1", c.getWorkoutId());
        assertEquals(25, c.getPointValue());
        assertEquals(ChallengeStatus.PENDING, c.getStatus());
        assertTrue(c.getDeadline() >= beforeMs + 5_000L && c.getDeadline() <= afterMs + 5_000L);
    }

    @Test
    void constructor_rejectsNullIdsOrSameSenderAndRecipient() {
        assertThrows(IllegalArgumentException.class, () ->
                new Challenge(null, "u1", "u2", "w1", 1_000L, 10));
        assertThrows(IllegalArgumentException.class, () ->
                new Challenge("chg-3", null, "u2", "w1", 1_000L, 10));
        assertThrows(IllegalArgumentException.class, () ->
                new Challenge("chg-3", "u1", null, "w1", 1_000L, 10));
        assertThrows(IllegalArgumentException.class, () ->
                new Challenge("chg-3", "u1", "u1", "w1", 1_000L, 10));
    }

    @Test
    void accept_onlyRecipientWhenPending_activatesChallenge() {
        pendingChallenge.accept("user-sender");
        assertEquals(ChallengeStatus.PENDING, pendingChallenge.getStatus());

        pendingChallenge.accept(null);
        assertEquals(ChallengeStatus.PENDING, pendingChallenge.getStatus());

        pendingChallenge.accept(new String("user-recipient"));
        assertEquals(ChallengeStatus.ACTIVE, pendingChallenge.getStatus());
    }

    @Test
    void decline_onlyRecipientWhenPending_marksDeclinedAndReturnsNull() {
        Challenge notDeclined = pendingChallenge.decline("user-sender");
        assertSame(pendingChallenge, notDeclined);
        assertEquals(ChallengeStatus.PENDING, pendingChallenge.getStatus());

        Challenge declinedResult = pendingChallenge.decline("user-recipient");
        assertNull(declinedResult);
        assertEquals(ChallengeStatus.DECLINED, pendingChallenge.getStatus());
    }

    @Test
    void cancel_onlySenderWhenPendingBeforeAccept_cancelsChallenge() {
        pendingChallenge.cancel("user-recipient");
        assertEquals(ChallengeStatus.PENDING, pendingChallenge.getStatus());

        pendingChallenge.cancel("user-sender");
        assertEquals(ChallengeStatus.CANCELLED, pendingChallenge.getStatus());

        Challenge acceptedChallenge = new Challenge("chg-4", "u1", "u2", "w1", 10_000L, 15);
        acceptedChallenge.accept("u2");
        acceptedChallenge.cancel("u1");
        assertEquals(ChallengeStatus.ACTIVE, acceptedChallenge.getStatus());
    }

    @Test
    void complete_onlyWhenActiveWithValidParticipantWinner_setsWinnerAndStatus() {
        // Cannot complete while PENDING
        pendingChallenge.complete("user-recipient");
        assertEquals(ChallengeStatus.PENDING, pendingChallenge.getStatus());
        assertNull(pendingChallenge.getWinnerId());

        pendingChallenge.accept("user-recipient");

        // Invalid winners ignored
        pendingChallenge.complete(null);
        pendingChallenge.complete("outsider-user");
        assertEquals(ChallengeStatus.ACTIVE, pendingChallenge.getStatus());
        assertNull(pendingChallenge.getWinnerId());

        // Valid winner completes challenge
        pendingChallenge.complete("user-sender");
        assertEquals(ChallengeStatus.COMPLETED, pendingChallenge.getStatus());
        assertEquals("user-sender", pendingChallenge.getWinnerId());
    }

    @Test
    void checkExpired_activePastDeadline_expiresAndReturnsTrue() {
        pendingChallenge.accept("user-recipient");
        pendingChallenge.setDeadline(Instant.now().toEpochMilli() - 1);

        assertTrue(pendingChallenge.checkExpired());
        assertEquals(ChallengeStatus.EXPIRED, pendingChallenge.getStatus());
    }

    @Test
    void checkExpired_notActiveOrBeforeDeadline_returnsFalse() {
        Challenge pendingWithPastOffset = new Challenge("chg-5", "u1", "u2", "w1", -10_000L, 10);
        assertFalse(pendingWithPastOffset.checkExpired());
        assertEquals(ChallengeStatus.PENDING, pendingWithPastOffset.getStatus());

        pendingChallenge.accept("user-recipient");
        pendingChallenge.setDeadline(Instant.now().toEpochMilli() + 60_000L);
        assertFalse(pendingChallenge.checkExpired());
        assertEquals(ChallengeStatus.ACTIVE, pendingChallenge.getStatus());
    }
}