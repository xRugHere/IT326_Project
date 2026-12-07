package com.bitfit.model;

import java.util.ArrayList;
import java.util.List;

/**
 * The social side of an account: friends, pending friend requests and challenges.
 * (Replaces the separate FriendList and ChallengeList classes.) Other users are stored by account ID.
 */
public class AccountProfile {

    private List<String> friendIds = new ArrayList<>();
    private List<String> pendingRequestIds = new ArrayList<>();   // accounts that sent this user a request
    private List<String> challengeIds = new ArrayList<>();

    public AccountProfile() {
    }

    /** Adds a pending request, unless the sender is already a friend or already has one pending. */
    public void receiveFriendRequest(String fromAccountId) {
        if (fromAccountId != null && !hasFriend(fromAccountId) && !hasPendingRequestFrom(fromAccountId)) {
            pendingRequestIds.add(fromAccountId);
        }
    }

    /** Moves the sender from pending requests to friends. Does nothing if there is no such request. */
    public void acceptFriendRequest(String fromAccountId) {
        if (pendingRequestIds.remove(fromAccountId)) {
            addFriend(fromAccountId);
        }
    }

    public void denyFriendRequest(String fromAccountId) {
        pendingRequestIds.remove(fromAccountId);
    }

    /** True if this account has a pending request from the given account. */
    public boolean hasPendingRequestFrom(String accountId) {
        return pendingRequestIds.contains(accountId);
    }

    public void addFriend(String accountId) {
        if (accountId != null && !friendIds.contains(accountId)) {
            friendIds.add(accountId);
        }
        pendingRequestIds.remove(accountId);
    }

    public void removeFriend(String accountId) {
        friendIds.remove(accountId);
    }

    public boolean hasFriend(String accountId) {
        return friendIds.contains(accountId);
    }

    public void addChallenge(String challengeId) {
        if (challengeId != null && !challengeIds.contains(challengeId)) {
            challengeIds.add(challengeId);
        }
    }

    public void removeChallenge(String challengeId) {
        challengeIds.remove(challengeId);
    }

    public List<String> getFriendIds() { return friendIds; }
    public void setFriendIds(List<String> friendIds) { this.friendIds = friendIds; }

    public List<String> getPendingRequestIds() { return pendingRequestIds; }
    public void setPendingRequestIds(List<String> pendingRequestIds) { this.pendingRequestIds = pendingRequestIds; }

    public List<String> getChallengeIds() { return challengeIds; }
    public void setChallengeIds(List<String> challengeIds) { this.challengeIds = challengeIds; }
}
