package com.bitfit.model;

/**
 * A rank tier such as "Gold II", decided by a user's total points.
 * Tiers: Bronze, Silver, Gold, Platinum, Diamond (divisions III, II, I of 200 points each), then Demon.
 */
public class Rank {

    public static final String[] TIERS = {"Bronze", "Silver", "Gold", "Platinum", "Diamond", "Demon"};
    public static final int DIVISIONS_PER_TIER = 3;
    public static final int POINTS_PER_DIVISION = 200;

    private String tier;
    private int division;
    private int minPoints;
    private int maxPoints;

    /** Required by Firestore to rebuild the object from the database. */
    public Rank() {
    }

    public Rank(String tier, int division, int minPoints, int maxPoints) {
        this.tier = tier;
        this.division = division;
        this.minPoints = minPoints;
        this.maxPoints = maxPoints;
    }

    private static final String[] ROMAN = {"", "I", "II", "III"};

    /**
     * Returns the rank a user holds with the given number of points.
     * Bronze III is 0-199, Bronze II 200-399, Bronze I 400-599, Silver III 600-799, ...,
     * Platinum I 2200-2399, Diamond III 2400-2599, ..., Diamond I 2800-2999, and Demon is 3000 and up.
     * Negative points count as 0.
     */
    public static Rank forPoints(int points) {
        //ensure non-negative
        int p = Math.max(0, points);
        int step = p / POINTS_PER_DIVISION;                        
        int rankedTiers = TIERS.length - 1;                        // every tier except Demon has divisions
        if (step >= rankedTiers * DIVISIONS_PER_TIER) { // Demon rank
            return new Rank(TIERS[TIERS.length - 1], 0, rankedTiers * DIVISIONS_PER_TIER * POINTS_PER_DIVISION, Integer.MAX_VALUE);
        }
        String tier = TIERS[step / DIVISIONS_PER_TIER];
        int division = DIVISIONS_PER_TIER - step % DIVISIONS_PER_TIER;   // III, then II, then I
        int min = step * POINTS_PER_DIVISION;
        return new Rank(tier, division, min, min + POINTS_PER_DIVISION - 1);
    }

    /** Points still needed to reach the next division (0 once a user is in Demon). */
    public int pointsToNextDivision(int currentPoints) {
        if (division == 0) {
            return 0;
        }
        return Math.max(0, maxPoints + 1 - currentPoints);
    }

    /** True if this rank is higher than the other one. */
    public boolean outranks(Rank other) {
        return other == null || minPoints > other.minPoints;
    }

    /** Readable name such as "Gold II" (not named getX so Firestore does not store it). */
    public String displayName() {
        if (division < 1 || division >= ROMAN.length) {
            return tier;                                           // Demon
        }
        return tier + " " + ROMAN[division];
    }

    public String getTier() { return tier; }
    public void setTier(String tier) { this.tier = tier; }

    public int getDivision() { return division; }
    public void setDivision(int division) { this.division = division; }

    public int getMinPoints() { return minPoints; }
    public void setMinPoints(int minPoints) { this.minPoints = minPoints; }

    public int getMaxPoints() { return maxPoints; }
    public void setMaxPoints(int maxPoints) { this.maxPoints = maxPoints; }
}
