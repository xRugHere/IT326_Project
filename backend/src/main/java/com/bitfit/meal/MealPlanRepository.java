package com.bitfit.meal;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import com.bitfit.model.WeeklyMealPlan;
import com.google.api.core.ApiFuture;
import com.google.cloud.firestore.DocumentSnapshot;

/**
 * REPOSITORY layer: the only place that reads or writes weekly meal plans, one per account.
 * {@link InFirestore} keeps them in "mealPlans" in production, {@link InMemory} is for local runs and tests
 */
public interface MealPlanRepository {

    Optional<WeeklyMealPlan> findByAccount(String accountId);

    /** inserts or replaces the account's plan and returns it */
    WeeklyMealPlan save(WeeklyMealPlan plan);

    /** keeps plans in memory (when the "firebase" profile is off) */
    @Repository
    @Profile("!firebase")
    class InMemory implements MealPlanRepository {

        private final Map<String, WeeklyMealPlan> plans = new ConcurrentHashMap<>();

        @Override
        public Optional<WeeklyMealPlan> findByAccount(String accountId) {
            return accountId == null ? Optional.empty() : Optional.ofNullable(plans.get(accountId));
        }

        @Override
        public WeeklyMealPlan save(WeeklyMealPlan plan) {
            plans.put(plan.getAccountId(), plan);
            return plan;
        }
    }

    /** firestore collection "mealPlans", document id = account id. active with the "firebase" profile */
    @Repository
    @Profile("firebase")
    class InFirestore implements MealPlanRepository {

        private static final String PLANS = "mealPlans";

        private final com.google.cloud.firestore.Firestore firestore;

        public InFirestore(com.google.cloud.firestore.Firestore firestore) {
            this.firestore = firestore;
        }

        @Override
        public Optional<WeeklyMealPlan> findByAccount(String accountId) {
            if (accountId == null) {
                return Optional.empty();
            }
            DocumentSnapshot snapshot = await(firestore.collection(PLANS).document(accountId).get());
            return Optional.ofNullable(snapshot.exists() ? snapshot.toObject(WeeklyMealPlan.class) : null);
        }

        @Override
        public WeeklyMealPlan save(WeeklyMealPlan plan) {
            await(firestore.collection(PLANS).document(plan.getAccountId()).set(plan));
            return plan;
        }

        private static <T> T await(ApiFuture<T> future) {
            try {
                return future.get();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while talking to Firestore", e);
            } catch (ExecutionException e) {
                throw new IllegalStateException("Firestore request failed", e.getCause());
            }
        }
    }
}
