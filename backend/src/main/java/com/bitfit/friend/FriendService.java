package com.bitfit.friend;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.bitfit.account.AccountRepository;
import com.bitfit.model.Account;
import com.bitfit.model.AccountProfile;
import com.bitfit.model.Progress;
import com.bitfit.model.Rank;

/**
 * SERVICE layer: the rules for friends (SRS send/accept/deny friend request, remove friend).
 * the lists themselves live on each account's AccountProfile, so this just changes both
 * people's accounts and saves them. every action hands back the whole friends page
 */
@Service
public class FriendService {

    // what someone sends to add a friend, their tag like "Marcos#0001"
    public record FriendRequest(String tag) {
    }

    // one friend card. no email or body stats, just what the friends tab shows
    public record FriendView(String accountId, String username, String friendCode, int totalPoints, String rank) {

        static FriendView of(Account account) {
            Progress progress = account.getProgress() == null ? new Progress() : account.getProgress();
            Rank rank = progress.getRank() == null ? Rank.forPoints(progress.getTotalPoints()) : progress.getRank();
            return new FriendView(account.getAccountId(), account.getUsername(), account.getFriendCode(),
                    progress.getTotalPoints(), rank.displayName());
        }
    }

    // everything on the friends tab in one go. incoming = requests people sent you, sent = ones you sent
    public record FriendsOverview(String myTag, List<FriendView> friends, List<FriendView> incoming, List<FriendView> sent) {
    }

    // message is what happened, e.g. "Friend request sent to Marcos"
    public record SendResult(String message, FriendsOverview friends) {
    }

    private final AccountRepository accounts;

    public FriendService(AccountRepository accounts) {
        this.accounts = accounts;
    }

    public FriendsOverview overview(Account me) {
        AccountProfile mine = profile(me);
        return new FriendsOverview(
                me.getUsername() + "#" + me.getFriendCode(),
                views(mine.getFriendIds()),
                views(mine.getPendingRequestIds()),
                accounts.findByPendingRequestFrom(me.getAccountId()).stream().map(FriendView::of).toList());
    }

    /** sends a friend request to whoever has this tag. if they already sent you one, you're just friends now */
    public SendResult sendRequest(Account me, String username, String friendCode) {
        Account them = accounts.findByTag(username, friendCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No one has the friend tag " + username + "#" + friendCode));
        String myId = me.getAccountId();
        String theirId = them.getAccountId();

        if (theirId.equals(myId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You can't add yourself");
        }
        if (profile(me).hasFriend(theirId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You're already friends with " + them.getUsername());
        }
        if (profile(them).hasRequestFrom(myId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You already sent " + them.getUsername() + " a request");
        }

        if (profile(me).hasRequestFrom(theirId)) {
            // they asked first, so sending one back is the same as accepting theirs
            befriend(me, them);
            return new SendResult("You and " + them.getUsername() + " are now friends", overview(me));
        }
        profile(them).receiveFriendRequest(myId);
        accounts.save(them);
        return new SendResult("Friend request sent to " + them.getUsername(), overview(me));
    }

    public FriendsOverview accept(Account me, String fromAccountId) {
        if (!profile(me).hasRequestFrom(fromAccountId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No friend request from that account");
        }
        Optional<Account> them = accounts.findById(fromAccountId);
        if (them.isEmpty()) {
            // they deleted their account after asking, so just clear it out
            profile(me).denyFriendRequest(fromAccountId);
            accounts.save(me);
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "That account doesn't exist anymore");
        }
        befriend(me, them.get());
        return overview(me);
    }

    public FriendsOverview deny(Account me, String fromAccountId) {
        if (!profile(me).hasRequestFrom(fromAccountId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No friend request from that account");
        }
        profile(me).denyFriendRequest(fromAccountId);
        accounts.save(me);
        return overview(me);
    }

    /** takes them off your list and you off theirs */
    public FriendsOverview remove(Account me, String friendAccountId) {
        if (!profile(me).hasFriend(friendAccountId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "That account isn't on your friends list");
        }
        profile(me).removeFriend(friendAccountId);
        accounts.save(me);
        accounts.findById(friendAccountId).ifPresent(them -> {
            profile(them).removeFriend(me.getAccountId());
            accounts.save(them);
        });
        return overview(me);
    }

    // both on each other's lists, and any requests between them cleared
    private void befriend(Account me, Account them) {
        profile(me).addFriend(them.getAccountId());
        profile(them).addFriend(me.getAccountId());
        accounts.save(me);
        accounts.save(them);
    }

    // accounts that got deleted are just skipped
    private List<FriendView> views(List<String> accountIds) {
        List<FriendView> found = new ArrayList<>();
        for (String id : accountIds) {
            accounts.findById(id).map(FriendView::of).ifPresent(found::add);
        }
        return found;
    }

    // older accounts might not have a profile saved yet
    private static AccountProfile profile(Account account) {
        if (account.getProfile() == null) {
            account.setProfile(new AccountProfile());
        }
        return account.getProfile();
    }
}
