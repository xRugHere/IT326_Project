package com.bitfit.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

public class AccountProfileTest {

    public static void main(String[] args) {
        AccountProfileTest tests = new AccountProfileTest();
        tests.receivingARequestAddsItToPending();
        tests.sameRequestIsOnlyStoredOnce();
        tests.requestFromAFriendIsIgnored();
        tests.nullRequestIsIgnored();
        tests.acceptingMovesRequestToFriends();
        tests.acceptingWithoutARequestDoesNothing();
        tests.denyingRemovesRequestWithoutAddingFriend();
        tests.addFriendClearsTheirPendingRequest();
        tests.sameFriendIsOnlyStoredOnce();
        tests.removeFriendRemovesThem();
        tests.challengesAreAddedOnceAndRemoved();
        tests.nullListsBecomeEmptyLists();
        System.out.println("All AccountProfile tests passed.");
    }

    // Friend requests

    @Test
    void receivingARequestAddsItToPending() {
        AccountProfile profile = new AccountProfile();
        profile.receiveFriendRequest("testname");

        assertEquals(List.of("testname"), profile.getPendingRequestIds());
        assertTrue(profile.hasRequestFrom("testname"));
        assertFalse(profile.hasFriend("testname"));
    }

    @Test
    void sameRequestIsOnlyStoredOnce() {
        AccountProfile profile = new AccountProfile();
        profile.receiveFriendRequest("testname");
        profile.receiveFriendRequest("testname");

        assertEquals(1, profile.getPendingRequestIds().size());
    }

    @Test
    void requestFromAFriendIsIgnored() {
        AccountProfile profile = new AccountProfile();
        profile.addFriend("testname");
        profile.receiveFriendRequest("testname");

        assertFalse(profile.hasRequestFrom("testname"));
        assertTrue(profile.getPendingRequestIds().isEmpty());
    }

    @Test
    void nullRequestIsIgnored() {
        AccountProfile profile = new AccountProfile();
        profile.receiveFriendRequest(null);

        assertTrue(profile.getPendingRequestIds().isEmpty());
    }

    @Test
    void acceptingMovesRequestToFriends() {
        AccountProfile profile = new AccountProfile();
        profile.receiveFriendRequest("testname");
        profile.acceptFriendRequest("testname");

        assertTrue(profile.hasFriend("testname"));
        assertFalse(profile.hasRequestFrom("testname"));
        assertEquals(List.of("testname"), profile.getFriendIds());
    }

    @Test
    void acceptingWithoutARequestDoesNothing() {
        AccountProfile profile = new AccountProfile();
        profile.acceptFriendRequest("testname");

        assertFalse(profile.hasFriend("testname"));
        assertTrue(profile.getFriendIds().isEmpty());
    }

    @Test
    void denyingRemovesRequestWithoutAddingFriend() {
        AccountProfile profile = new AccountProfile();
        profile.receiveFriendRequest("testname");
        profile.denyFriendRequest("testname");

        assertFalse(profile.hasRequestFrom("testname"));
        assertFalse(profile.hasFriend("testname"));
    }

    // Friends

    @Test
    void addFriendClearsTheirPendingRequest() {
        AccountProfile profile = new AccountProfile();
        profile.receiveFriendRequest("testname");
        profile.addFriend("testname");

        assertTrue(profile.hasFriend("testname"));
        assertFalse(profile.hasRequestFrom("testname"));
    }

    @Test
    void sameFriendIsOnlyStoredOnce() {
        AccountProfile profile = new AccountProfile();
        profile.addFriend("testname");
        profile.addFriend("testname");

        assertEquals(1, profile.getFriendIds().size());
    }

    @Test
    void removeFriendRemovesThem() {
        AccountProfile profile = new AccountProfile();
        profile.addFriend("testname");
        profile.addFriend("testname2");
        profile.removeFriend("testname");

        assertFalse(profile.hasFriend("testname"));
        assertTrue(profile.hasFriend("testname2"));
    }

    // Challenges

    @Test
    void challengesAreAddedOnceAndRemoved() {
        AccountProfile profile = new AccountProfile();
        profile.addChallenge("challenge-1");
        profile.addChallenge("challenge-1");
        assertEquals(List.of("challenge-1"), profile.getChallengeIds());

        profile.removeChallenge("challenge-1");
        assertTrue(profile.getChallengeIds().isEmpty());
    }

    // Setters

    @Test
    void nullListsBecomeEmptyLists() {
        AccountProfile profile = new AccountProfile();
        profile.setFriendIds(null);
        profile.setPendingRequestIds(null);
        profile.setChallengeIds(null);

        assertNotNull(profile.getFriendIds());
        assertNotNull(profile.getPendingRequestIds());
        assertNotNull(profile.getChallengeIds());

        // The methods still work after a null was set
        profile.receiveFriendRequest("testname");
        profile.acceptFriendRequest("testname");
        profile.addChallenge("challenge-1");
        assertTrue(profile.hasFriend("testname"));
        assertEquals(1, profile.getChallengeIds().size());
    }
}
