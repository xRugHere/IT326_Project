package com.bitfit.friend;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import com.bitfit.account.AccountService;
import com.bitfit.auth.TokenVerifier;
import com.bitfit.friend.FriendService.FriendRequest;
import com.bitfit.friend.FriendService.FriendsOverview;
import com.bitfit.friend.FriendService.SendResult;
import com.bitfit.model.Account;

/**
 * HANDLER layer: works out who's asking from their login token, checks the friend tag looks
 * right, then passes it to FriendService
 */
@Component
public class FriendHandler {

    // same format as AccountHandler.TAG: a username, "#", and the 4 digit friend code
    static final Pattern TAG = Pattern.compile("([A-Za-z0-9_]{3,20})#(\\d{4})");
    static final String BAD_TAG = "Enter a friend tag like Marcos#0001";

    private final FriendService friends;
    private final AccountService accountService;
    private final TokenVerifier tokenVerifier;

    public FriendHandler(FriendService friends, AccountService accountService, TokenVerifier tokenVerifier) {
        this.friends = friends;
        this.accountService = accountService;
        this.tokenVerifier = tokenVerifier;
    }

    public FriendsOverview getFriends(String authorizationHeader) {
        return friends.overview(account(authorizationHeader));
    }

    public SendResult sendRequest(String authorizationHeader, FriendRequest request) {
        Account me = account(authorizationHeader);
        String tag = request == null || request.tag() == null ? "" : request.tag().trim();
        Matcher match = TAG.matcher(tag);
        if (!match.matches() || match.group(2).equals("0000")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, BAD_TAG);
        }
        return friends.sendRequest(me, match.group(1), match.group(2));
    }

    public FriendsOverview accept(String authorizationHeader, String fromAccountId) {
        return friends.accept(account(authorizationHeader), fromAccountId);
    }

    public FriendsOverview deny(String authorizationHeader, String fromAccountId) {
        return friends.deny(account(authorizationHeader), fromAccountId);
    }

    public FriendsOverview remove(String authorizationHeader, String friendAccountId) {
        return friends.remove(account(authorizationHeader), friendAccountId);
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
