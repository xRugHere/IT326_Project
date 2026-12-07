package com.bitfit.friend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.bitfit.account.AccountRepository;
import com.bitfit.account.AccountService;
import com.bitfit.account.CopyingAccountRepository;
import com.bitfit.friend.FriendService.FriendView;
import com.bitfit.friend.FriendService.FriendsOverview;
import com.bitfit.model.Account;

class FriendServiceTest {

    private AccountRepository repository;
    private AccountService accounts;
    private FriendService friends;
    private Account marcos;
    private Account bob;

    @BeforeEach
    void setUp() {
        repository = new CopyingAccountRepository();
        accounts = new AccountService(repository);
        friends = new FriendService(repository);
        marcos = create("uid-marcos", "Marcos");
        bob = create("uid-bob", "Bob");
    }

    @Test
    void sendingPutsTheRequestOnTheirAccount() {
        String message = friends.sendRequest(marcos, "Bob", bob.getFriendCode()).message();

        assertEquals("Friend request sent to Bob", message);
        assertEquals(List.of("Bob"), names(friends.overview(fresh(marcos)).sent()));
        assertEquals(List.of("Marcos"), names(friends.overview(fresh(bob)).incoming()));
        assertTrue(friends.overview(fresh(marcos)).friends().isEmpty());
    }

    @Test
    void acceptingMakesYouBothFriends() {
        friends.sendRequest(marcos, "Bob", bob.getFriendCode());

        FriendsOverview bobs = friends.accept(fresh(bob), marcos.getAccountId());

        assertEquals(List.of("Marcos"), names(bobs.friends()));
        assertTrue(bobs.incoming().isEmpty());
        FriendsOverview marcoss = friends.overview(fresh(marcos));
        assertEquals(List.of("Bob"), names(marcoss.friends()));
        assertTrue(marcoss.sent().isEmpty());
    }

    @Test
    void denyingJustDropsTheRequest() {
        friends.sendRequest(marcos, "Bob", bob.getFriendCode());

        FriendsOverview bobs = friends.deny(fresh(bob), marcos.getAccountId());

        assertTrue(bobs.incoming().isEmpty());
        assertTrue(bobs.friends().isEmpty());
        assertTrue(friends.overview(fresh(marcos)).sent().isEmpty());
        assertTrue(friends.overview(fresh(marcos)).friends().isEmpty());
    }

    @Test
    void sendingBackWhenTheyAlreadyAskedMakesYouFriends() {
        friends.sendRequest(marcos, "Bob", bob.getFriendCode());

        String message = friends.sendRequest(fresh(bob), "Marcos", marcos.getFriendCode()).message();

        assertEquals("You and Marcos are now friends", message);
        assertEquals(List.of("Bob"), names(friends.overview(fresh(marcos)).friends()));
        assertEquals(List.of("Marcos"), names(friends.overview(fresh(bob)).friends()));
        assertTrue(friends.overview(fresh(bob)).incoming().isEmpty());
    }

    @Test
    void tagIgnoresUsernameCase() {
        friends.sendRequest(marcos, "bOB", bob.getFriendCode());
        assertEquals(List.of("Marcos"), names(friends.overview(fresh(bob)).incoming()));
    }

    @Test
    void cantAddYourself() {
        assertStatus(HttpStatus.BAD_REQUEST, () -> friends.sendRequest(marcos, "Marcos", marcos.getFriendCode()));
    }

    @Test
    void unknownTagIsNotFound() {
        String otherCode = bob.getFriendCode().equals("0001") ? "0002" : "0001";
        ResponseStatusException e = assertStatus(HttpStatus.NOT_FOUND, () -> friends.sendRequest(marcos, "Bob", otherCode));
        assertEquals("No one has the friend tag Bob#" + otherCode, e.getReason());
    }

    @Test
    void cantSendTwiceOrToAFriend() {
        friends.sendRequest(marcos, "Bob", bob.getFriendCode());
        assertStatus(HttpStatus.CONFLICT, () -> friends.sendRequest(fresh(marcos), "Bob", bob.getFriendCode()));

        friends.accept(fresh(bob), marcos.getAccountId());
        assertStatus(HttpStatus.CONFLICT, () -> friends.sendRequest(fresh(marcos), "Bob", bob.getFriendCode()));
        assertStatus(HttpStatus.CONFLICT, () -> friends.sendRequest(fresh(bob), "Marcos", marcos.getFriendCode()));
    }

    @Test
    void acceptOrDenyWithNoRequestIsNotFound() {
        assertStatus(HttpStatus.NOT_FOUND, () -> friends.accept(bob, marcos.getAccountId()));
        assertStatus(HttpStatus.NOT_FOUND, () -> friends.deny(bob, marcos.getAccountId()));
    }

    @Test
    void removingTakesYouOffBothLists() {
        makeFriends();

        FriendsOverview marcoss = friends.remove(fresh(marcos), bob.getAccountId());

        assertTrue(marcoss.friends().isEmpty());
        assertTrue(friends.overview(fresh(bob)).friends().isEmpty());
        assertStatus(HttpStatus.NOT_FOUND, () -> friends.remove(fresh(marcos), bob.getAccountId()));
    }

    @Test
    void overviewShowsYourTagAndSkipsDeletedAccounts() {
        makeFriends();
        repository.deleteById(bob.getAccountId()); // gone without the usual cleanup

        FriendsOverview marcoss = friends.overview(fresh(marcos));

        assertEquals("Marcos#" + marcos.getFriendCode(), marcoss.myTag());
        assertTrue(marcoss.friends().isEmpty());
    }

    @Test
    void acceptingFromADeletedAccountClearsTheRequest() {
        friends.sendRequest(marcos, "Bob", bob.getFriendCode());
        repository.deleteById(marcos.getAccountId());

        assertStatus(HttpStatus.NOT_FOUND, () -> friends.accept(fresh(bob), marcos.getAccountId()));
        assertTrue(fresh(bob).getProfile().getPendingRequestIds().isEmpty());
    }

    @Test
    void friendCardsShowRankAndPoints() {
        FriendView card = FriendView.of(fresh(bob));
        assertEquals("Bob", card.username());
        assertEquals(bob.getFriendCode(), card.friendCode());
        assertEquals(0, card.totalPoints());
        assertTrue(card.rank().startsWith("Bronze"), card.rank());
    }

    // ---- helpers

    private void makeFriends() {
        friends.sendRequest(marcos, "Bob", bob.getFriendCode());
        friends.accept(fresh(bob), marcos.getAccountId());
    }

    private Account create(String uid, String username) {
        Account account = new Account();
        account.setFirebaseUid(uid);
        account.setEmail(uid + "@example.com");
        account.setUsername(username);
        return accounts.createAccount(account);
    }

    // what's saved right now, like loading it again on the next request
    private Account fresh(Account account) {
        return repository.findById(account.getAccountId()).orElseThrow();
    }

    private static List<String> names(List<FriendView> people) {
        return people.stream().map(FriendView::username).toList();
    }

    private static ResponseStatusException assertStatus(HttpStatus expected, Executable code) {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, code);
        assertEquals(expected, e.getStatusCode());
        return e;
    }
}
