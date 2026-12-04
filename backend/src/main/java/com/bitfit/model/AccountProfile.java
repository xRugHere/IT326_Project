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

    // adds a request to the list of pending requests, ignores if already a friend or if the request is already in the list
    public void receiveFriendRequest(String fromAccountId) {
        if (fromAccountId == null || friendIds.contains(fromAccountId) || pendingRequestIds.contains(fromAccountId)) {
            return;
        }
        pendingRequestIds.add(fromAccountId);
    }

    // sets the request as accepted, adds the account to the friend list and removes the request from the pending list
    public void acceptFriendRequest(String fromAccountId) {
        if (pendingRequestIds.remove(fromAccountId)) {
            addFriend(fromAccountId);
        }
    }

    // Removes the request from the list of pending requests. Does nothing if there was no request from that account
    public void denyFriendRequest(String fromAccountId) {
        pendingRequestIds.remove(fromAccountId);
    }

    // check if there is a pending request from the given account
    public boolean hasRequestFrom(String accountId) {
        return pendingRequestIds.contains(accountId);
    }

    // ignores if already a friend and removes the request if it exists
    public void addFriend(String accountId) {
        if (accountId == null) {
            return;
        }
        pendingRequestIds.remove(accountId);
        if (!friendIds.contains(accountId)) {
            friendIds.add(accountId);
        }
    }

    public void removeFriend(String accountId) {
        friendIds.remove(accountId);
    }

    public boolean hasFriend(String accountId) {
        return friendIds.contains(accountId);
    }

    // adds a challenge, its ignored if the challenge is already in the list
    public void addChallenge(String challengeId) {
        if (challengeId != null && !challengeIds.contains(challengeId)) {
            challengeIds.add(challengeId);
        }
    }

    public void removeChallenge(String challengeId) {
        challengeIds.remove(challengeId);
    }

    public List<String> getFriendIds() { return friendIds; }
    public void setFriendIds(List<String> friendIds) { this.friendIds = friendIds == null ? new ArrayList<>() : friendIds; }

    public List<String> getPendingRequestIds() { return pendingRequestIds; }
    public void setPendingRequestIds(List<String> pendingRequestIds) {
        this.pendingRequestIds = pendingRequestIds == null ? new ArrayList<>() : pendingRequestIds;
    }

    public List<String> getChallengeIds() { return challengeIds; }
    public void setChallengeIds(List<String> challengeIds) { this.challengeIds = challengeIds == null ? new ArrayList<>() : challengeIds; }
}
