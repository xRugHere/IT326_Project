package com.bitfit.challenge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.bitfit.account.AccountRepository;
import com.bitfit.account.AccountService;
import com.bitfit.account.CopyingAccountRepository;
import com.bitfit.auth.DevTokenVerifier;
import com.bitfit.challenge.ChallengeService.NewChallenge;
import com.bitfit.model.Account;

class ChallengeHandlerTest {

    private static final String ANA = "Bearer dev:uid-ana:ana@example.com";

    private ChallengeHandler handler;
    private Account ana;

    @BeforeEach
    void setUp() {
        AccountRepository accounts = new CopyingAccountRepository();
        AccountService accountService = new AccountService(accounts);
        ChallengeService service = new ChallengeService(new ChallengeServiceTest.CopyingChallengeRepository(), accounts);
        handler = new ChallengeHandler(service, accountService, new DevTokenVerifier());
        Account account = new Account();
        account.setFirebaseUid("uid-ana");
        account.setUsername("ana");
        ana = accountService.createAccount(account);
    }

    @Test
    void needsALogin() {
        assertStatus(HttpStatus.UNAUTHORIZED, () -> handler.getChallenges(null));
        assertStatus(HttpStatus.NOT_FOUND, () -> handler.getChallenges("Bearer dev:uid-new:new@example.com"));
    }

    @Test
    void reportsEveryProblemAtOnce() {
        ResponseStatusException e = assertStatus(HttpStatus.BAD_REQUEST,
                () -> handler.send(ANA, new NewChallenge(" ", "hi", 0, 500)));
        assertEquals("Pick a friend to challenge; Describe the challenge in 3-100 characters; "
                + "Deadline must be 1-7 days; Points must be 5-100", e.getReason());

        assertStatus(HttpStatus.BAD_REQUEST, () -> handler.send(ANA, null));
        assertStatus(HttpStatus.BAD_REQUEST, () -> handler.send(ANA, new NewChallenge("x", "run", null, null)));
        assertStatus(HttpStatus.BAD_REQUEST, () -> handler.send(ANA, new NewChallenge("x", "a".repeat(101), 1, 10)));
    }

    @Test
    void cantChallengeYourself() {
        ResponseStatusException e = assertStatus(HttpStatus.BAD_REQUEST,
                () -> handler.send(ANA, new NewChallenge(ana.getAccountId(), "run a mile", 1, 10)));
        assertEquals("You can't challenge yourself", e.getReason());
    }

    private static ResponseStatusException assertStatus(HttpStatus expected, Executable code) {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, code);
        assertEquals(expected, e.getStatusCode());
        return e;
    }
}
