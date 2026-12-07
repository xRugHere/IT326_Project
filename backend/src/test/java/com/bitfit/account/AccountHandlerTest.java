package com.bitfit.account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.bitfit.auth.DevTokenVerifier;
import com.bitfit.exception.BadRequestException;
import com.bitfit.exception.ForbiddenException;
import com.bitfit.exception.NotFoundException;
import com.bitfit.exception.UnauthorizedException;

class AccountHandlerTest {

    private static final String MARCOS = "Bearer dev:uid-marcos:marcos@example.com";
    private static final String BOB = "Bearer dev:uid-BOB:BOB@example.com";

    private AccountHandler handler;

    @BeforeEach
    void setUp() {
        handler = new AccountHandler(new AccountService(new InMemoryAccountRepository()), new DevTokenVerifier());
    }

    private static CreateAccountRequest validRequest(String username) {
        return new CreateAccountRequest(username, 21, 70.0, 175.0);
    }

    private static UpdateAccountRequest updateUsername(String username) {
        return new UpdateAccountRequest(username, null, null, null, null, null, null, null, null, null);
    }

    @Test
    void createUsesTheLoginForIdAndEmail() {
        AccountResponse created = handler.createAccount(MARCOS, validRequest("Marcos"));

        assertEquals("marcos@example.com", created.email());
        assertEquals("Marcos", created.username());
        assertEquals("Bronze III", created.rank());
        assertEquals(200, created.pointsToNextRank());
        // The same login now finds the same account.
        assertEquals(created.accountId(), handler.getMyAccount(MARCOS).accountId());
    }

    @Test
    void requestsWithoutALoginAreRejected() {
        assertThrows(UnauthorizedException.class, () -> handler.createAccount(null, validRequest("Marcos")));
        assertThrows(UnauthorizedException.class, () -> handler.getMyAccount("Basic abc"));
        assertThrows(UnauthorizedException.class, () -> handler.getMyAccount("Bearer "));
        assertThrows(UnauthorizedException.class, () -> handler.getMyAccount("Bearer not-a-real-token"));
    }

    @Test
    void createReportsEveryProblemAtOnce() {
        BadRequestException e = assertThrows(BadRequestException.class, () -> handler.createAccount(MARCOS, new CreateAccountRequest("no spaces", 5, null, 5000.0)));
        String message = e.getReason();
        assertTrue(message.contains("Username"), message);
        assertTrue(message.contains("Age"), message);
        assertTrue(message.contains("Height is required"), message);
        assertTrue(message.contains("Weight"), message);
    }

    @Test
    void missingBodyIsRejected() {
        assertThrows(BadRequestException.class, () -> handler.createAccount(MARCOS, null));
        assertThrows(BadRequestException.class, () -> handler.updateAccount(MARCOS, "any-id", null));
    }

    @Test
    void findNeedsAFullTag() {
        handler.createAccount(MARCOS, validRequest("Marcos"));
        for (String bad : Arrays.asList(null, "", "Marcos", "Marcos#1", "Marcos#00001", "Marcos#abcd", "#0001", "Marcos#0000")) {
            assertThrows(BadRequestException.class, () -> handler.findAccount(BOB, bad));
        }
    }

    @Test
    void findByTagIgnoresCaseAndSpaces() {
        AccountResponse marcos = handler.createAccount(MARCOS, validRequest("Marcos"));
        AccountResponse found = handler.findAccount(BOB, " marcos#" + marcos.friendCode() + " ");
        assertEquals(marcos.accountId(), found.accountId());
        assertEquals(null, found.email());   // other users can't see Marcos's email
        assertThrows(NotFoundException.class, () -> handler.findAccount(BOB, "Marcos#" + otherCode(marcos.friendCode())));
    }

    private static String otherCode(String code) {
        return code.equals("0001") ? "0002" : "0001";
    }

    @Test
    void updateCleansPreferenceLists() {
        AccountResponse marcos = handler.createAccount(MARCOS, validRequest("Marcos"));
        UpdateAccountRequest request = new UpdateAccountRequest(null, null, null, null, null, null,
                Arrays.asList(" Peanuts ", "peanuts", "", null, "Shellfish"),
                List.of("  Olives"), null, null);

        AccountResponse updated = handler.updateAccount(MARCOS, marcos.accountId(), request);

        assertEquals(List.of("Peanuts", "Shellfish"), updated.allergies());
        assertEquals(List.of("Olives"), updated.dislikedFoods());
        assertEquals(List.of(), updated.favoriteFoods());           // not sent, unchanged (still empty)
    }

    @Test
    void cannotEditOrDeleteSomeoneElsesAccount() {
        AccountResponse marcos = handler.createAccount(MARCOS, validRequest("Marcos"));
        handler.createAccount(BOB, validRequest("BOB"));

        assertThrows(ForbiddenException.class, () -> handler.updateAccount(BOB, marcos.accountId(), updateUsername("Stolen")));
        assertThrows(ForbiddenException.class, () -> handler.deleteAccount(BOB, marcos.accountId()));
        assertEquals("Marcos", handler.getAccount(BOB, marcos.accountId()).username());
    }

    @Test
    void updateRejectsBadUsername() {
        AccountResponse marcos = handler.createAccount(MARCOS, validRequest("Marcos"));
        assertThrows(BadRequestException.class, () -> handler.updateAccount(MARCOS, marcos.accountId(), updateUsername("ab")));
        assertThrows(BadRequestException.class,
                () -> handler.updateAccount(MARCOS, marcos.accountId(), updateUsername("way_too_long_username_here")));
        assertThrows(BadRequestException.class, () -> handler.updateAccount(MARCOS, marcos.accountId(), updateUsername("bad name")));
        assertEquals("Marcos_2", handler.updateAccount(MARCOS, marcos.accountId(), updateUsername("Marcos_2")).username());
    }
}
