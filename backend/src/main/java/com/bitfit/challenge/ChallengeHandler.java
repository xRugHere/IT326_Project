package com.bitfit.challenge;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import com.bitfit.account.AccountService;
import com.bitfit.auth.TokenVerifier;
import com.bitfit.challenge.ChallengeService.ChallengeResult;
import com.bitfit.challenge.ChallengeService.ChallengesOverview;
import com.bitfit.challenge.ChallengeService.NewChallenge;
import com.bitfit.model.Account;

/**
 * HANDLER layer: works out who's asking from their login token and checks a new challenge is
 * filled in right (every problem at once, split by "; "), then passes it to ChallengeService
 */
@Component
public class ChallengeHandler {

    static final int MIN_DESCRIPTION = 3, MAX_DESCRIPTION = 100;
    static final int MIN_DAYS = 1, MAX_DAYS = 7;
    static final int MIN_POINTS = 5, MAX_POINTS = 100;

    private final ChallengeService challenges;
    private final AccountService accountService;
    private final TokenVerifier tokenVerifier;

    public ChallengeHandler(ChallengeService challenges, AccountService accountService, TokenVerifier tokenVerifier) {
        this.challenges = challenges;
        this.accountService = accountService;
        this.tokenVerifier = tokenVerifier;
    }

    public ChallengesOverview getChallenges(String authorizationHeader) {
        return challenges.overview(account(authorizationHeader));
    }

    public ChallengeResult send(String authorizationHeader, NewChallenge request) {
        Account me = account(authorizationHeader);
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body is required");
        }
        List<String> problems = new ArrayList<>();
        if (request.friendAccountId() == null || request.friendAccountId().isBlank()) {
            problems.add("Pick a friend to challenge");
        }
        String description = request.description() == null ? "" : request.description().trim();
        if (description.length() < MIN_DESCRIPTION || description.length() > MAX_DESCRIPTION) {
            problems.add("Describe the challenge in " + MIN_DESCRIPTION + "-" + MAX_DESCRIPTION + " characters");
        }
        if (request.days() == null || request.days() < MIN_DAYS || request.days() > MAX_DAYS) {
            problems.add("Deadline must be " + MIN_DAYS + "-" + MAX_DAYS + " days");
        }
        if (request.points() == null || request.points() < MIN_POINTS || request.points() > MAX_POINTS) {
            problems.add("Points must be " + MIN_POINTS + "-" + MAX_POINTS);
        }
        if (!problems.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, String.join("; ", problems));
        }
        if (request.friendAccountId().equals(me.getAccountId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You can't challenge yourself");
        }
        return challenges.send(me, request.friendAccountId(), description, request.days(), request.points());
    }

    public ChallengeResult accept(String authorizationHeader, String challengeId) {
        return challenges.accept(account(authorizationHeader), challengeId);
    }

    public ChallengeResult decline(String authorizationHeader, String challengeId) {
        return challenges.decline(account(authorizationHeader), challengeId);
    }

    public ChallengeResult cancel(String authorizationHeader, String challengeId) {
        return challenges.cancel(account(authorizationHeader), challengeId);
    }

    public ChallengeResult complete(String authorizationHeader, String challengeId) {
        return challenges.complete(account(authorizationHeader), challengeId);
    }

    // the signed in user's account. 401 with no login, 404 if they haven't set up their account yet
    private Account account(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in first");
        }
        String uid = tokenVerifier.verify(authorizationHeader.substring("Bearer ".length()).trim()).uid();
        return accountService.getAccountByFirebaseUid(uid);
    }
}
