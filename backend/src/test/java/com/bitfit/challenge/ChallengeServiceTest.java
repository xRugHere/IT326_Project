package com.bitfit.challenge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.bitfit.account.AccountRepository;
import com.bitfit.account.AccountService;
import com.bitfit.account.CopyingAccountRepository;
import com.bitfit.challenge.ChallengeService.ChallengeView;
import com.bitfit.challenge.ChallengeService.ChallengesOverview;
import com.bitfit.friend.FriendService;
import com.bitfit.model.Account;
import com.bitfit.model.Challenge;
import com.fasterxml.jackson.databind.ObjectMapper;

class ChallengeServiceTest {

    private static final long DAY = ChallengeService.DAY_MS;

    private final MovableClock clock = new MovableClock();
    private AccountRepository accounts;
    private ChallengeService challenges;
    private Account ana;
    private Account ben;
    private Account cal; // not friends with anyone

    @BeforeEach
    void setUp() {
        accounts = new CopyingAccountRepository();
        challenges = new ChallengeService(new CopyingChallengeRepository(), accounts, clock);
        AccountService accountService = new AccountService(accounts);
        ana = create(accountService, "uid-ana", "ana");
        ben = create(accountService, "uid-ben", "ben");
        cal = create(accountService, "uid-cal", "cal");
        FriendService friends = new FriendService(accounts);
        friends.sendRequest(fresh(ana), "ben", ben.getFriendCode());
        friends.accept(fresh(ben), ana.getAccountId());
    }

    @Test
    void sendingShowsUpForBothPeople() {
        String message = challenges.send(fresh(ana), ben.getAccountId(), "50 push-ups", 3, 40).message();
        assertEquals("Challenge sent to ben", message);

        ChallengeView sent = only(challenges.overview(fresh(ana)).sent());
        assertEquals("50 push-ups", sent.description());
        assertEquals(40, sent.pointValue());
        assertEquals(clock.millis() + 3 * DAY, sent.deadline());
        assertEquals("PENDING", sent.status());
        assertTrue(sent.sentByMe());
        assertEquals("ben", sent.toUsername());

        ChallengeView incoming = only(challenges.overview(fresh(ben)).incoming());
        assertFalse(incoming.sentByMe());
        assertEquals("ana", incoming.fromUsername());
    }

    @Test
    void canOnlyChallengeFriends() {
        assertStatus(HttpStatus.FORBIDDEN, () -> challenges.send(fresh(ana), cal.getAccountId(), "run a mile", 1, 10));
        assertStatus(HttpStatus.NOT_FOUND, () -> challenges.send(fresh(ana), "nobody", "run a mile", 1, 10));
    }

    @Test
    void acceptingMakesItActiveForBoth() {
        String id = send();
        challenges.accept(fresh(ben), id);

        ChallengesOverview bens = challenges.overview(fresh(ben));
        assertTrue(bens.incoming().isEmpty());
        assertEquals("ACTIVE", only(bens.active()).status());
        assertFalse(only(bens.active()).sentByMe());
        assertTrue(only(challenges.overview(fresh(ana)).active()).sentByMe());
        assertTrue(challenges.overview(fresh(ana)).sent().isEmpty());
    }

    @Test
    void decliningEndsUpInRecentForBoth() {
        String id = send();
        challenges.decline(fresh(ben), id);

        assertEquals("DECLINED", only(challenges.overview(fresh(ben)).recent()).status());
        assertEquals("DECLINED", only(challenges.overview(fresh(ana)).recent()).status());
        assertStatus(HttpStatus.CONFLICT, () -> challenges.accept(fresh(ben), id));
    }

    @Test
    void senderCanCancelBeforeItsAccepted() {
        String id = send();
        challenges.cancel(fresh(ana), id);

        assertTrue(challenges.overview(fresh(ana)).sent().isEmpty());
        ChallengesOverview bens = challenges.overview(fresh(ben));
        assertTrue(bens.incoming().isEmpty());
        assertTrue(bens.recent().isEmpty()); // cancelled ones just disappear
        assertStatus(HttpStatus.CONFLICT, () -> challenges.accept(fresh(ben), id));
    }

    @Test
    void onlyTheRightPersonCanAnswer() {
        String id = send();
        assertStatus(HttpStatus.FORBIDDEN, () -> challenges.accept(fresh(ana), id));
        assertStatus(HttpStatus.FORBIDDEN, () -> challenges.decline(fresh(ana), id));
        assertStatus(HttpStatus.FORBIDDEN, () -> challenges.cancel(fresh(ben), id));
        assertStatus(HttpStatus.NOT_FOUND, () -> challenges.accept(fresh(cal), id)); // strangers can't even see it

        challenges.accept(fresh(ben), id);
        assertStatus(HttpStatus.CONFLICT, () -> challenges.cancel(fresh(ana), id)); // too late to take back
    }

    @Test
    void finishingGivesTheRecipientThePoints() {
        String id = send();
        challenges.accept(fresh(ben), id);

        String message = challenges.complete(fresh(ben), id).message();

        assertEquals("Nice! +40 points", message);
        assertEquals(40, fresh(ben).getProgress().getTotalPoints());
        assertEquals(0, fresh(ana).getProgress().getTotalPoints());
        assertEquals("COMPLETED", only(challenges.overview(fresh(ana)).recent()).status());
        assertTrue(challenges.overview(fresh(ben)).active().isEmpty());
        assertStatus(HttpStatus.CONFLICT, () -> challenges.complete(fresh(ben), id)); // no double points
    }

    @Test
    void finishingRules() {
        String id = send();
        assertStatus(HttpStatus.CONFLICT, () -> challenges.complete(fresh(ben), id)); // not accepted yet
        challenges.accept(fresh(ben), id);
        assertStatus(HttpStatus.FORBIDDEN, () -> challenges.complete(fresh(ana), id)); // sender doesn't do it
    }

    @Test
    void rankingUpIsMentioned() {
        for (int i = 0; i < 2; i++) {
            String id = challenges.send(fresh(ana), ben.getAccountId(), "big one " + i, 1, 100).challenges().sent().get(0).challengeId();
            challenges.accept(fresh(ben), id);
            String message = challenges.complete(fresh(ben), id).message();
            if (i == 1) {
                assertEquals("Nice! +100 points. You ranked up to Bronze II", message);
            }
        }
    }

    @Test
    void missingTheDeadlineExpiresIt() {
        String waiting = send();
        String accepted = challenges.send(fresh(ana), ben.getAccountId(), "plank 2 min", 3, 20).challenges().sent().get(1).challengeId();
        challenges.accept(fresh(ben), accepted);

        clock.advance(3 * DAY + 1);

        ChallengesOverview bens = challenges.overview(fresh(ben));
        assertTrue(bens.incoming().isEmpty());
        assertTrue(bens.active().isEmpty());
        assertEquals(List.of("EXPIRED", "EXPIRED"), bens.recent().stream().map(ChallengeView::status).toList());
        ResponseStatusException e = assertStatus(HttpStatus.CONFLICT, () -> challenges.complete(fresh(ben), accepted));
        assertEquals("Too late, this challenge expired", e.getReason());
        assertStatus(HttpStatus.CONFLICT, () -> challenges.accept(fresh(ben), waiting));
        assertEquals(0, fresh(ben).getProgress().getTotalPoints());
    }

    @Test
    void finishingRightBeforeTheDeadlineCounts() {
        String id = send();
        challenges.accept(fresh(ben), id);
        clock.advance(3 * DAY);
        assertEquals("Nice! +40 points", challenges.complete(fresh(ben), id).message());
    }

    @Test
    void recentOnlyKeepsTheLastFew() {
        for (int i = 0; i < ChallengeService.RECENT_LIMIT + 2; i++) {
            String id = challenges.send(fresh(ana), ben.getAccountId(), "task " + i, 1, 10).challenges().sent().get(0).challengeId();
            challenges.decline(fresh(ben), id);
        }
        assertEquals(ChallengeService.RECENT_LIMIT, challenges.overview(fresh(ana)).recent().size());
    }

    @Test
    void statsCountEverythingNotJustTheRecentFew() {
        for (int i = 0; i < ChallengeService.RECENT_LIMIT + 1; i++) { // more than recent keeps
            String id = challenges.send(fresh(ana), ben.getAccountId(), "task " + i, 1, 10).challenges().sent().get(0).challengeId();
            challenges.accept(fresh(ben), id);
            challenges.complete(fresh(ben), id);
        }
        String late = send();
        challenges.accept(fresh(ben), late);
        clock.advance(3 * DAY + 1);

        ChallengeService.ChallengeStats bens = challenges.overview(fresh(ben)).stats();
        assertEquals(6, bens.finished());
        assertEquals(1, bens.missed());
        assertEquals(60, bens.pointsEarned());
        assertEquals(0, bens.friendsFinished());
        assertEquals(6, challenges.overview(fresh(ana)).stats().friendsFinished());
        assertEquals(0, challenges.overview(fresh(ana)).stats().finished());
    }

    @Test
    void challengesWithDeletedAccountsAreSkipped() {
        send();
        accounts.deleteById(ana.getAccountId());
        assertTrue(challenges.overview(fresh(ben)).incoming().isEmpty());
    }

    // ---- helpers

    // ana challenges ben to 50 push-ups in 3 days for 40 points, returns the challenge id
    private String send() {
        return challenges.send(fresh(ana), ben.getAccountId(), "50 push-ups", 3, 40).challenges().sent().get(0).challengeId();
    }

    private static Account create(AccountService service, String uid, String username) {
        Account account = new Account();
        account.setFirebaseUid(uid);
        account.setUsername(username);
        return service.createAccount(account);
    }

    private Account fresh(Account account) {
        return accounts.findById(account.getAccountId()).orElseThrow();
    }

    private static ChallengeView only(List<ChallengeView> list) {
        assertEquals(1, list.size(), list.toString());
        return list.get(0);
    }

    private static ResponseStatusException assertStatus(HttpStatus expected, Executable code) {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, code);
        assertEquals(expected, e.getStatusCode());
        return e;
    }

    // a clock the tests can move forward to get past deadlines
    static class MovableClock extends Clock {
        private long now = Instant.parse("2026-12-01T12:00:00Z").toEpochMilli();

        void advance(long ms) { now += ms; }

        @Override public long millis() { return now; }
        @Override public Instant instant() { return Instant.ofEpochMilli(now); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
    }

    // copies like firestore does, so a change only sticks if it's saved
    static class CopyingChallengeRepository implements ChallengeRepository {
        private final InMemoryChallengeRepository stored = new InMemoryChallengeRepository();
        private final ObjectMapper json = new ObjectMapper();

        private Challenge copy(Challenge challenge) {
            try {
                return json.readValue(json.writeValueAsString(challenge), Challenge.class);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }

        @Override public Challenge save(Challenge c) { stored.save(copy(c)); return c; }
        @Override public Optional<Challenge> findById(String id) { return stored.findById(id).map(this::copy); }
        @Override public List<Challenge> findBySender(String id) { return stored.findBySender(id).stream().map(this::copy).toList(); }
        @Override public List<Challenge> findByRecipient(String id) { return stored.findByRecipient(id).stream().map(this::copy).toList(); }
    }
}
