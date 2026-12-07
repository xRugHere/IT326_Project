package com.bitfit.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RankAndProgressTest {

    @Test
    void everyDivisionIs200Points() {
        // Bronze, Silver, Gold, Platinum, Diamond each go III -> II -> I, 200 points per division.
        String[] tiers = {"Bronze", "Silver", "Gold", "Platinum", "Diamond"};
        String[] divisions = {"III", "II", "I"};
        int min = 0;
        for (String tier : tiers) {
            for (String division : divisions) {
                String name = tier + " " + division;
                assertEquals(name, Rank.forPoints(min).displayName(), "first point of " + name);
                assertEquals(name, Rank.forPoints(min + 199).displayName(), "last point of " + name);
                assertEquals(min, Rank.forPoints(min).getMinPoints());
                assertEquals(min + 199, Rank.forPoints(min).getMaxPoints());
                min += 200;
            }
        }
        assertEquals(3000, min);   // Demon starts right after Diamond I
    }

    @Test
    void rankBoundaries() {
        assertEquals("Bronze III", Rank.forPoints(0).displayName());
        assertEquals("Bronze III", Rank.forPoints(199).displayName());
        assertEquals("Bronze II", Rank.forPoints(200).displayName());
        assertEquals("Bronze I", Rank.forPoints(599).displayName());
        assertEquals("Silver III", Rank.forPoints(600).displayName());
        assertEquals("Gold II", Rank.forPoints(1400).displayName());
        assertEquals("Platinum I", Rank.forPoints(2399).displayName());
        assertEquals("Diamond III", Rank.forPoints(2400).displayName());
        assertEquals("Diamond II", Rank.forPoints(2600).displayName());
        assertEquals("Diamond I", Rank.forPoints(2999).displayName());
        assertEquals("Demon", Rank.forPoints(3000).displayName());
        assertEquals("Demon", Rank.forPoints(1_000_000).displayName());
        assertEquals("Bronze III", Rank.forPoints(-50).displayName());

        Rank demon = Rank.forPoints(3000);
        assertEquals(3000, demon.getMinPoints());
        assertEquals(0, demon.getDivision());                     // Demon has no III/II/I
        assertTrue(demon.outranks(Rank.forPoints(2999)));
        assertFalse(Rank.forPoints(5000).outranks(demon));        // all Demons are the same rank

        Rank silverThree = Rank.forPoints(650);
        assertEquals(600, silverThree.getMinPoints());
        assertEquals(799, silverThree.getMaxPoints());
        assertTrue(Rank.forPoints(800).outranks(silverThree));
        assertFalse(silverThree.outranks(Rank.forPoints(700)));
    }

    @Test
    void pointsToNextDivision() {
        assertEquals(200, Rank.forPoints(0).pointsToNextDivision(0));
        assertEquals(1, Rank.forPoints(199).pointsToNextDivision(199));
        assertEquals(150, Rank.forPoints(650).pointsToNextDivision(650));
        assertEquals(1, Rank.forPoints(2999).pointsToNextDivision(2999));   // Diamond I -> Demon
        assertEquals(0, Rank.forPoints(3000).pointsToNextDivision(3000));   // nothing above Demon
        assertEquals(0, Rank.forPoints(5000).pointsToNextDivision(5000));
    }

    @Test
    void addingPointsReportsRankUps() {
        Progress progress = new Progress();
        assertEquals("Bronze III", progress.getRank().displayName());
        assertFalse(progress.addPoints(150));                   // 150: still Bronze III
        assertTrue(progress.addPoints(60));                     // 210 -> Bronze II
        assertEquals("Bronze II", progress.getRank().displayName());
        assertTrue(progress.addPoints(2500));                   // 2710 -> Diamond II
        assertEquals("Diamond II", progress.getRank().displayName());
        assertTrue(progress.addPoints(290));                    // 3000 -> Demon
        assertEquals("Demon", progress.getRank().displayName());
        assertFalse(progress.addPoints(5000));                  // already Demon: no further rank-up
        assertThrows(IllegalArgumentException.class, () -> progress.addPoints(-1));
    }

    @Test
    void recordWorkoutAndMeals() {
        Progress progress = new Progress();
        assertTrue(progress.recordWorkout("log-1", 250));       // 250 -> Bronze II
        assertFalse(progress.recordWorkout("log-1", 100));      // same log again: ignored, no points
        assertEquals(1, progress.getWorkoutsCompleted());
        assertEquals(1, progress.getWorkoutHistory().size());
        assertEquals(250, progress.getTotalPoints());

        progress.recordMeal(500);
        progress.recordMeal(700);
        assertEquals(1200, progress.getCaloriesToday());
        progress.startNewDay();
        assertEquals(0, progress.getCaloriesToday());
        assertEquals(java.util.List.of(1200), progress.getCalorieHistory());
        assertThrows(IllegalArgumentException.class, () -> progress.recordMeal(-10));
        assertThrows(IllegalArgumentException.class, () -> progress.recordWorkout(" ", 10));
        assertThrows(IllegalArgumentException.class, () -> progress.recordWorkout("log-2", -5));
    }

    @Test
    void challengeLifecycle() {

    }

    @Test
    void friendRequests() {
        AccountProfile profile = new AccountProfile();
        profile.receiveFriendRequest("bob");
        profile.receiveFriendRequest("bob");                  // no duplicates
        profile.receiveFriendRequest("billy");
        assertEquals(2, profile.getPendingRequestIds().size());

        profile.acceptFriendRequest("bob");
        assertTrue(profile.hasFriend("bob"));
        assertFalse(profile.hasRequestFrom("bob"));

        profile.denyFriendRequest("billy");
        assertFalse(profile.hasRequestFrom("billy"));
        assertFalse(profile.hasFriend("billy"));

        profile.receiveFriendRequest("bob");                  // already a friend: ignored
        assertFalse(profile.hasRequestFrom("bob"));
        profile.acceptFriendRequest("joe");                // no such request: nothing happens
        assertFalse(profile.hasFriend("joe"));

        profile.removeFriend("bob");
        assertFalse(profile.hasFriend("bob"));
    }

    @Test
    void mealAndPlanCalories() {

    }

    @Test
    void leaderboardOrdersAndFilters() {

    }

    private static Account account(String id, String username, int points) {
        Account account = new Account();
        account.setAccountId(id);
        account.setUsername(username);
        account.getProgress().addPoints(points);
        return account;
    }
}
