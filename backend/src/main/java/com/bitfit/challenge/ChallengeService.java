package com.bitfit.challenge;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.bitfit.account.AccountRepository;
import com.bitfit.model.Account;
import com.bitfit.model.Challenge;
import com.bitfit.model.ChallengeStatus;
import com.bitfit.model.Progress;

/**
 * SERVICE layer: the rules for challenges (SRS create/accept/decline/cancel challenge).
 * challenges are one sided: the sender picks something for a friend to do, and only the
 * recipient has to finish it before the deadline. finishing in time gives them the points,
 * missing the deadline just expires it
 */
@Service
public class ChallengeService {

    static final long DAY_MS = 24L * 60 * 60 * 1000;
    static final int RECENT_LIMIT = 5;

    // what the sender fills in. the handler checks the sizes before it gets here
    public record NewChallenge(String friendAccountId, String description, Integer days, Integer points) {
    }

    // one challenge card. sentByMe = the person looking sent it (so they wait, the other person does it)
    public record ChallengeView(String challengeId, String description, int pointValue, long deadline, String status,
                                String fromAccountId, String fromUsername, String toAccountId, String toUsername,
                                boolean sentByMe) {
    }

    // all time totals for the progress page. finished/missed = ones sent to you that you did or ran out of time on,
    // pointsEarned = from the ones you finished, friendsFinished = ones you sent that your friend did
    public record ChallengeStats(int finished, int missed, int pointsEarned, int friendsFinished) {
    }

    // everything on the challenges tab. sent/incoming are still waiting to be accepted,
    // recent is the last few that finished (completed, expired or declined)
    public record ChallengesOverview(List<ChallengeView> sent, List<ChallengeView> active, List<ChallengeView> incoming,
                                     List<ChallengeView> recent, ChallengeStats stats) {
    }

    // message is what happened, e.g. "Challenge sent to Marcos"
    public record ChallengeResult(String message, ChallengesOverview challenges) {
    }

    private final ChallengeRepository challenges;
    private final AccountRepository accounts;
    private final Clock clock;

    @Autowired
    public ChallengeService(ChallengeRepository challenges, AccountRepository accounts) {
        this(challenges, accounts, Clock.systemUTC());
    }

    ChallengeService(ChallengeRepository challenges, AccountRepository accounts, Clock clock) {
        this.challenges = challenges;
        this.accounts = accounts;
        this.clock = clock;
    }

    public ChallengesOverview overview(Account me) {
        String myId = me.getAccountId();
        List<Challenge> mine = new ArrayList<>(challenges.findBySender(myId));
        mine.addAll(challenges.findByRecipient(myId));

        Map<String, Optional<Account>> people = new HashMap<>(); // so each person is only looked up once
        List<ChallengeView> sent = new ArrayList<>(), active = new ArrayList<>(), incoming = new ArrayList<>(), recent = new ArrayList<>();
        int finished = 0, missed = 0, pointsEarned = 0, friendsFinished = 0;
        mine.sort(Comparator.comparingLong(Challenge::getDeadline));
        for (Challenge challenge : mine) {
            expireIfLate(challenge);
            boolean toMe = myId.equals(challenge.getRecipientId());
            if (challenge.getStatus() == ChallengeStatus.COMPLETED && toMe) {
                finished++;
                pointsEarned += challenge.getPointValue();
            } else if (challenge.getStatus() == ChallengeStatus.COMPLETED) {
                friendsFinished++;
            } else if (challenge.getStatus() == ChallengeStatus.EXPIRED && toMe) {
                missed++;
            }
            Optional<ChallengeView> view = view(challenge, myId, people);
            if (view.isEmpty()) {
                continue; // the other person deleted their account
            }
            boolean sentByMe = myId.equals(challenge.getSenderId());
            switch (challenge.getStatus()) {
                case PENDING -> (sentByMe ? sent : incoming).add(view.get());
                case ACTIVE -> active.add(view.get());
                case COMPLETED, EXPIRED, DECLINED -> recent.add(0, view.get()); // newest deadline first
                case CANCELLED -> { } // the sender took it back, nothing to show
            }
        }
        return new ChallengesOverview(sent, active, incoming, recent.stream().limit(RECENT_LIMIT).toList(),
                new ChallengeStats(finished, missed, pointsEarned, friendsFinished));
    }

    /** sends one of your friends a challenge, they have `days` days to do it */
    public ChallengeResult send(Account me, String friendAccountId, String description, int days, int points) {
        Account friend = accounts.findById(friendAccountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No account with that ID"));
        if (me.getProfile() == null || !me.getProfile().hasFriend(friendAccountId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only challenge your friends");
        }
        // the constructor also stops you challenging yourself. the deadline is set from our clock after
        Challenge challenge = new Challenge(UUID.randomUUID().toString(), me.getAccountId(), friendAccountId, null, 0, points);
        challenge.setDeadline(clock.millis() + days * DAY_MS);
        challenge.setDescription(description);
        challenges.save(challenge);
        return new ChallengeResult("Challenge sent to " + friend.getUsername(), overview(me));
    }

    public ChallengeResult accept(Account me, String challengeId) {
        Challenge challenge = waiting(load(me, challengeId), me, true);
        challenge.accept(me.getAccountId());
        challenges.save(challenge);
        return new ChallengeResult("Challenge accepted. Finish it before the deadline for "
                + challenge.getPointValue() + " points", overview(me));
    }

    public ChallengeResult decline(Account me, String challengeId) {
        Challenge challenge = waiting(load(me, challengeId), me, true);
        challenge.decline(me.getAccountId());
        challenges.save(challenge);
        return new ChallengeResult("Challenge declined", overview(me));
    }

    /** the sender takes it back before it's accepted */
    public ChallengeResult cancel(Account me, String challengeId) {
        Challenge challenge = waiting(load(me, challengeId), me, false);
        challenge.cancel(me.getAccountId());
        challenges.save(challenge);
        return new ChallengeResult("Challenge cancelled", overview(me));
    }

    /** the recipient says they did it. in time = they get the points */
    public ChallengeResult complete(Account me, String challengeId) {
        Challenge challenge = load(me, challengeId);
        if (!me.getAccountId().equals(challenge.getRecipientId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the person who was challenged can finish it");
        }
        if (challenge.getStatus() == ChallengeStatus.EXPIRED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Too late, this challenge expired");
        }
        if (challenge.getStatus() != ChallengeStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only an accepted challenge can be finished");
        }
        challenge.complete(me.getAccountId());
        challenges.save(challenge);

        if (me.getProgress() == null) {
            me.setProgress(new Progress());
        }
        boolean rankedUp = me.getProgress().addPoints(challenge.getPointValue());
        accounts.save(me);
        String message = "Nice! +" + challenge.getPointValue() + " points";
        if (rankedUp) {
            message += ". You ranked up to " + me.getProgress().getRank().displayName();
        }
        return new ChallengeResult(message, overview(me));
    }

    // ---- helpers

    // a challenge you're part of, already expired if its deadline passed. someone else's is a 404 so ids can't be poked at
    private Challenge load(Account me, String challengeId) {
        Challenge challenge = challenges.findById(challengeId)
                .filter(c -> me.getAccountId().equals(c.getSenderId()) || me.getAccountId().equals(c.getRecipientId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No challenge with that ID"));
        expireIfLate(challenge);
        return challenge;
    }

    // checks it's still waiting to be accepted and that the right person is answering it
    private static Challenge waiting(Challenge challenge, Account me, boolean recipientAnswers) {
        String allowed = recipientAnswers ? challenge.getRecipientId() : challenge.getSenderId();
        if (!me.getAccountId().equals(allowed)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    recipientAnswers ? "Only the person who was challenged can answer it" : "Only the sender can cancel it");
        }
        if (challenge.getStatus() != ChallengeStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This challenge was already " + challenge.getStatus().name().toLowerCase());
        }
        return challenge;
    }

    // waiting or accepted challenges past their deadline expire. saved so everyone sees it the same way
    private void expireIfLate(Challenge challenge) {
        boolean open = challenge.getStatus() == ChallengeStatus.PENDING || challenge.getStatus() == ChallengeStatus.ACTIVE;
        if (open && clock.millis() > challenge.getDeadline()) {
            challenge.setStatus(ChallengeStatus.EXPIRED);
            challenges.save(challenge);
        }
    }

    private Optional<ChallengeView> view(Challenge c, String myId, Map<String, Optional<Account>> people) {
        Optional<Account> from = people.computeIfAbsent(c.getSenderId(), accounts::findById);
        Optional<Account> to = people.computeIfAbsent(c.getRecipientId(), accounts::findById);
        if (from.isEmpty() || to.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new ChallengeView(c.getChallengeId(), c.getDescription(), c.getPointValue(), c.getDeadline(),
                c.getStatus().name(), c.getSenderId(), from.get().getUsername(), c.getRecipientId(), to.get().getUsername(),
                myId.equals(c.getSenderId())));
    }
}
