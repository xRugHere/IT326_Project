package com.bitfit.plan;

/**
 * JSON body for PUT /api/plans/me/goal, like { "goal": "BUILD_MUSCLE", "date": "2026-12-02" }.
 * date is the user's today from their device so the week matches their time zone, same as
 * workout logs. it can be left out and the server's date is used instead
 */
public record SetGoalRequest(
        String goal,
        String date) {
}
