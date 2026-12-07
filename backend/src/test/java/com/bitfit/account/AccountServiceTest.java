package com.bitfit.account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.bitfit.model.Account;

class AccountServiceTest {

    private InMemoryAccountRepository repository;
    private AccountService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryAccountRepository();
        service = new AccountService(repository);
    }

    @Test
    void createAccountSetsUpIdFriendCodeAndStartingRank() {
        Account created = service.createAccount(newAccount("uid-1", "Marcos"));

        assertNotNull(created.getAccountId());
        assertTrue(created.getFriendCode().matches("\\d{4}"));
        assertNotEquals("0000", created.getFriendCode());
        assertEquals("Marcos#" + created.getFriendCode(), created.tag());
        assertEquals(0, created.getProgress().getTotalPoints());
        assertEquals("Bronze III", created.getProgress().getRank().displayName());
        assertTrue(created.getProfile().getFriendIds().isEmpty());
        assertTrue(created.getCreatedAt() > 0);
        assertTrue(repository.findById(created.getAccountId()).isPresent());
    }

    @Test
    void friendCodesAreUniqueForTheSameUsername() {
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            codes.add(service.createAccount(newAccount("uid-" + i, "Sam")).getFriendCode());
        }
        assertEquals(200, codes.size());
    }

    @Test
    void sameLoginCannotCreateTwoAccounts() {
        service.createAccount(newAccount("uid-1", "Marcos"));
        assertStatus(HttpStatus.CONFLICT, () -> service.createAccount(newAccount("uid-1", "MarcosAgain")));
    }

    @Test
    void sameUsernameGetsADifferentNumber() {
        Account first = service.createAccount(newAccount("uid-1", "Marcos"));
        Account second = service.createAccount(newAccount("uid-2", "mARCOS"));
        assertNotEquals(first.getFriendCode(), second.getFriendCode());
        assertEquals(2, repository.findAllByUsername("marcos").size());
    }

    @Test
    void tooManyAccountsWithOneUsernameIsAConflict() {
        for (int n = 1; n <= AccountService.MAX_FRIEND_CODE; n++) {
            Account taken = newAccount("uid-" + n, "Sam");
            taken.setAccountId("id-" + n);
            taken.setFriendCode(String.format("%04d", n));
            repository.save(taken);
        }
        assertStatus(HttpStatus.CONFLICT, () -> service.createAccount(newAccount("uid-new", "Sam")));
        assertTrue(service.createAccount(newAccount("uid-other", "Sammy")).getFriendCode().matches("\\d{4}"));
    }

    @Test
    void usersCanOnlyChangeTheirOwnAccount() {
        Account marcos = service.createAccount(newAccount("uid-marcos", "Marcos"));
        AccountUpdate update = new AccountUpdate(null, null, "hacked", null, null, null, null, null, null, null);

        assertStatus(HttpStatus.FORBIDDEN, () -> service.updateAccount("uid-bob", marcos.getAccountId(), update));
        assertStatus(HttpStatus.FORBIDDEN, () -> service.deleteAccount("uid-bob", marcos.getAccountId()));
        assertTrue(repository.findById(marcos.getAccountId()).isPresent());
        assertNotEquals("hacked", repository.findById(marcos.getAccountId()).get().getBio());
    }

    @Test
    void findsAccountByLogin() {
        Account created = service.createAccount(newAccount("uid-1", "Marcos"));
        assertEquals(created.getAccountId(), service.getAccountByFirebaseUid("uid-1").getAccountId());
        assertStatus(HttpStatus.NOT_FOUND, () -> service.getAccountByFirebaseUid("uid-nobody"));
    }

    @Test
    void findsAccountByTag() {
        Account created = service.createAccount(newAccount("uid-1", "Marcos"));
        assertEquals(created.getAccountId(), service.getAccountByTag("marcos", created.getFriendCode()).getAccountId());
    }

    @Test
    void missingAccountThrowsNotFound() {
        assertStatus(HttpStatus.NOT_FOUND, () -> service.getAccount("no-such-id"));
        assertStatus(HttpStatus.NOT_FOUND, () -> service.getAccountByTag("nobody", "0001"));
    }

    @Test
    void updateChangesOnlyTheFieldsSent() {
        Account marcos = service.createAccount(newAccount("uid-1", "Marcos"));
        AccountUpdate update = new AccountUpdate(null, null, "Leg day every day", null, null, 182.5,
                List.of("Peanuts"), null, null, null);

        Account updated = service.updateAccount("uid-1", marcos.getAccountId(), update);

        assertEquals("Leg day every day", updated.getBio());
        assertEquals(182.5, updated.getWeightLbs());
        assertEquals(List.of("Peanuts"), updated.getAllergies());
        assertEquals("Marcos", updated.getUsername());          // not sent, unchanged
        assertEquals(20, updated.getAge());                     // not sent, unchanged
        assertEquals(70.0, updated.getHeightInches());           // not sent, unchanged
    }

    @Test
    void renamingKeepsTheNumberUnlessItIsTaken() {
        Account bob = service.createAccount(newAccount("uid-bob", "bob"));
        Account marcos = service.createAccount(newAccount("uid-marcos", "Marcos"));

        // Marcos#1234 -> Jordan#1234: nobody else is Jordan, so the number stays.
        String code = marcos.getFriendCode();
        AccountUpdate toJordan = new AccountUpdate("Jordan", null, null, null, null, null, null, null, null, null);
        Account jordan = service.updateAccount("uid-marcos", marcos.getAccountId(), toJordan);
        assertEquals("Jordan#" + code, jordan.tag());

        // Make Jordan's number collide with bob's, then rename to bob: a new number is picked.
        jordan.setFriendCode(bob.getFriendCode());
        repository.save(jordan);
        AccountUpdate tobob = new AccountUpdate("bob", null, null, null, null, null, null, null, null, null);
        Account renamed = service.updateAccount("uid-marcos", marcos.getAccountId(), tobob);
        assertEquals("bob", renamed.getUsername());
        assertNotEquals(bob.getFriendCode(), renamed.getFriendCode());

        // Changing only the capitals of your own name keeps the number.
        String before = renamed.getFriendCode();
        AccountUpdate recase = new AccountUpdate("bob", null, null, null, null, null, null, null, null, null);
        assertEquals(before, service.updateAccount("uid-marcos", marcos.getAccountId(), recase).getFriendCode());
    }

    @Test
    void deleteRemovesAccountFromFriendsAndPendingRequests() {
        Account marcos = service.createAccount(newAccount("uid-marcos", "Marcos"));
        Account bob = service.createAccount(newAccount("uid-bob", "bob"));
        Account billy = service.createAccount(newAccount("uid-billy", "billy"));

        // Marcos and bob are friends; Marcos has a request pending with billy.
        marcos.getProfile().addFriend(bob.getAccountId());
        bob.getProfile().addFriend(marcos.getAccountId());
        billy.getProfile().receiveFriendRequest(marcos.getAccountId());
        repository.save(marcos);
        repository.save(bob);
        repository.save(billy);

        service.deleteAccount("uid-marcos", marcos.getAccountId());

        assertFalse(repository.findById(marcos.getAccountId()).isPresent());
        assertFalse(repository.findById(bob.getAccountId()).get().getProfile().hasFriend(marcos.getAccountId()));
        assertFalse(repository.findById(billy.getAccountId()).get().getProfile().hasRequestFrom(marcos.getAccountId()));
    }

    private Account newAccount(String firebaseUid, String username) {
        Account account = new Account();
        account.setFirebaseUid(firebaseUid);
        account.setUsername(username);
        account.setEmail(username.toLowerCase() + "@example.com");
        account.setAge(20);
        account.setHeightInches(70.0);
        account.setWeightLbs(170.0);
        return account;
    }

    /** Runs the code and checks that it fails with this HTTP status (e.g. NOT_FOUND = 404). */
    private static ResponseStatusException assertStatus(HttpStatus expected, Executable code) {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, code);
        assertEquals(expected, e.getStatusCode());
        return e;
    }
}
