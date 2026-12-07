package com.bitfit.friend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.bitfit.account.AccountRepository;
import com.bitfit.account.AccountService;
import com.bitfit.account.CopyingAccountRepository;
import com.bitfit.auth.DevTokenVerifier;
import com.bitfit.friend.FriendService.FriendRequest;
import com.bitfit.friend.FriendService.FriendView;
import com.bitfit.model.Account;

class FriendHandlerTest {

    private static final String MARCOS = "Bearer dev:uid-marcos:marcos@example.com";
    private static final String BOB = "Bearer dev:uid-bob:bob@example.com";
    private static final String NO_ACCOUNT = "Bearer dev:uid-new:new@example.com";

    private FriendHandler handler;
    private Account bob;

    @BeforeEach
    void setUp() {
        AccountRepository repository = new CopyingAccountRepository();
        AccountService accounts = new AccountService(repository);
        handler = new FriendHandler(new FriendService(repository), accounts, new DevTokenVerifier());
        create(accounts, "uid-marcos", "Marcos");
        bob = create(accounts, "uid-bob", "Bob");
    }

    @Test
    void needsALogin() {
        assertStatus(HttpStatus.UNAUTHORIZED, () -> handler.getFriends(null));
        assertStatus(HttpStatus.UNAUTHORIZED, () -> handler.getFriends("Basic abc"));
    }

    @Test
    void needsAnAccountSetUp() {
        ResponseStatusException e = assertStatus(HttpStatus.NOT_FOUND, () -> handler.getFriends(NO_ACCOUNT));
        assertEquals("No BitFit account for this login yet", e.getReason());
    }

    @Test
    void badTagsAreRejected() {
        for (String bad : new String[] {"", "Bob", "Bob#12", "Bob#12345", "Bob#0000", "b#0001", "Bob 0001"}) {
            ResponseStatusException e = assertStatus(HttpStatus.BAD_REQUEST, () -> handler.sendRequest(MARCOS, new FriendRequest(bad)));
            assertEquals(FriendHandler.BAD_TAG, e.getReason());
        }
        assertStatus(HttpStatus.BAD_REQUEST, () -> handler.sendRequest(MARCOS, null));
        assertStatus(HttpStatus.BAD_REQUEST, () -> handler.sendRequest(MARCOS, new FriendRequest(null)));
    }

    @Test
    void sendAndAcceptByTag() {
        String tag = "  Bob#" + bob.getFriendCode() + " ";
        assertEquals("Friend request sent to Bob", handler.sendRequest(MARCOS, new FriendRequest(tag)).message());

        List<FriendView> incoming = handler.getFriends(BOB).incoming();
        assertEquals(1, incoming.size());

        List<FriendView> bobsFriends = handler.accept(BOB, incoming.get(0).accountId()).friends();
        assertEquals("Marcos", bobsFriends.get(0).username());
        assertEquals("Bob", handler.getFriends(MARCOS).friends().get(0).username());
    }

    private static Account create(AccountService accounts, String uid, String username) {
        Account account = new Account();
        account.setFirebaseUid(uid);
        account.setUsername(username);
        return accounts.createAccount(account);
    }

    private static ResponseStatusException assertStatus(HttpStatus expected, Executable code) {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, code);
        assertEquals(expected, e.getStatusCode());
        return e;
    }
}
