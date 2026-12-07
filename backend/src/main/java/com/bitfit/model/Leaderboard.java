package com.bitfit.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * A ranked list of accounts (SRS 3.1.27-3.1.28). It is built on request from the accounts
 * it ranks, so it is not stored in the database.
 */
public final class Leaderboard {

    public enum Type { FRIENDS, GLOBAL }

    public enum SortMetric { POINTS, WORKOUTS_COMPLETED }

    private final Type type;
    private final List<Account> entries;
    private SortMetric sortMetric = SortMetric.POINTS;

    public Leaderboard(Type type, Collection<Account> accounts) {
        this.type = type;
        this.entries = accounts == null
                ? new ArrayList<>()
                : new ArrayList<>(accounts);
        sortBy(SortMetric.POINTS);
    }

    /** Re-orders the board, highest first; ties broken by username. */
    public void sortBy(SortMetric metric) {
        //this.sortMetric = metric;
        if (metric == null) {
            throw new IllegalArgumentException("Sort metric is required");
        }

        sortMetric = metric;
        entries.sort(Comparator
                .comparingInt((Account account) -> metricValue(account))
                .reversed()
                .thenComparing(account -> usernameForSort(account),
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
    }

    /** 1-based position of an account on the board, or -1 if it is not on it. */
    public int positionOf(String accountId) {
        if (accountId == null) {
            return -1;
        }
        for (int i = 0; i < entries.size(); i++) {
            Account account = entries.get(i);
            if (account != null && accountId.equals(account.getAccountId())) {
                return i + 1;
            }
        }
        return -1;
    }

    /** Accounts whose username contains the search text. */
    public List<Account> filterByUsername(String searchText) {
        if (searchText == null) {
            return List.of();
        }

        String needle = searchText.toLowerCase(Locale.ROOT);
        List<Account> matches = new ArrayList<>();
        for (Account account : entries) {
            if (account != null && account.getUsername() != null
                    && account.getUsername().toLowerCase(Locale.ROOT).contains(needle)) {
                matches.add(account);
            }
        }
        return Collections.unmodifiableList(matches);
    }

    private int metricValue(Account account) {
        if (account == null || account.getProgress() == null) {
            return 0;
        }
        return sortMetric == SortMetric.WORKOUTS_COMPLETED
                ? account.getProgress().getWorkoutsCompleted()
                : account.getProgress().getTotalPoints();
    }

    private String usernameForSort(Account account) {
        return account == null ? null : account.getUsername();
    }

    public Type getType() { return type; }

    public SortMetric getSortMetric() { return sortMetric; }

    public List<Account> getEntries() { return Collections.unmodifiableList(entries); }
}
