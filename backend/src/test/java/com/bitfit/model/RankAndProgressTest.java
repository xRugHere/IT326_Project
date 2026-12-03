package com.bitfit.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RankAndProgressTest {

    @Test
    void rankBoundaries() {
        assertEquals("Bronze III", Rank.forPoints(0).displayName());
        assertEquals("Bronze II", Rank.forPoints(200).displayName());
        assertEquals("Bronze I", Rank.forPoints(400).displayName());
        assertEquals("Silver III", Rank.forPoints(600).displayName());
        assertEquals("Platinum I", Rank.forPoints(1800).displayName());
        assertEquals("Diamond", Rank.forPoints(2400).displayName());
        assertEquals("Diamond", Rank.forPoints(5000).displayName());
        assertEquals(2400, Rank.forPoints(2400).getMinPoints());
        assertEquals(Integer.MAX_VALUE, Rank.forPoints(2400).getMaxPoints());
    }

    @Test
    void pointsToNextDivision() {
        assertEquals(200, Rank.forPoints(0).pointsToNextDivision(0));
        assertEquals(100, Rank.forPoints(100).pointsToNextDivision(100));
        assertEquals(0, Rank.forPoints(2400).pointsToNextDivision(2400));
        assertTrue(Rank.forPoints(400).outranks(Rank.forPoints(200)));
        assertFalse(Rank.forPoints(200).outranks(Rank.forPoints(400)));
        assertFalse(Rank.forPoints(200).outranks(null));
    }

    @Test
    void addingPointsReportsRankUps() {
        Progress progress = new Progress();
        assertEquals("Bronze III", progress.getRank().displayName());
        assertFalse(progress.addPoints(199));
        assertTrue(progress.addPoints(1));
        assertEquals(200, progress.getTotalPoints());
        assertEquals("Bronze II", progress.getRank().displayName());
    }

    @Test
    void recordWorkoutAndMeals() {
        Progress progress = new Progress();
        assertTrue(progress.recordWorkout("workout-1", 200));
        assertFalse(progress.recordWorkout("workout-1", 200));
        assertEquals(1, progress.getWorkoutsCompleted());
        assertEquals(1, progress.getWorkoutHistory().size());
        assertEquals(200, progress.getTotalPoints());

        progress.recordMeal(600);
        progress.recordMeal(250);
        assertEquals(850, progress.getCaloriesToday());
        progress.startNewDay();
        assertEquals(0, progress.getCaloriesToday());
        assertEquals(1, progress.getCalorieHistory().size());
        assertEquals(850, progress.getCalorieHistory().get(0));

        assertThrows(IllegalArgumentException.class, () -> progress.addPoints(-1));
        assertThrows(IllegalArgumentException.class, () -> progress.recordMeal(-1));
    }

    private static Account account(String id, String username, int points) {
        Account account = new Account();
        account.setAccountId(id);
        account.setUsername(username);
        account.getProgress().setTotalPoints(points);
        return account;
    }
}
