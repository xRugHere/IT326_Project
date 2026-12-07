import { useMemo } from 'react'
import WorkoutsChart from './WorkoutsChart'
import { useProfile } from '../../profile/useProfile'
import { workoutStats } from '../../profile/stats'
import { POINTS_PER_DIVISION, rankProgress, workoutsPerWeek } from '../../profile/progress'
import { useWeeklyPlan } from '../../workouts/useWeeklyPlan'
import { DAYS, addDays, dayLabel, dayOf, todayIso, weekStart } from '../../workouts/types'
import { useChallenges } from '../../challenges/useChallenges'
import { timeLeft } from '../../challenges/types'
import { useFriends } from '../../friends/useFriends'
import { useRecipes } from '../../meals/useRecipes'
import { useMealPlan } from '../../meals/useMealPlan'
import { MEAL_TYPES } from '../../meals/types'

// the home page: everything you've done so far in one place. rank and points, workouts,
// challenges, friends and this week's workouts + meals side by side

function ProgressTab() {
  const { profile, loading: profileLoading } = useProfile()
  const { plan, logs } = useWeeklyPlan()
  const challenges = useChallenges()
  const friends = useFriends()
  const { builtIn, mine } = useRecipes()
  const recipes = useMemo(() => [...mine, ...builtIn], [mine, builtIn])
  const { plan: mealPlan } = useMealPlan(recipes)

  const stats = workoutStats(logs, plan)
  const weeks = workoutsPerWeek(logs)
  const rank = rankProgress(profile.totalPoints)
  const today = todayIso()
  const monday = weekStart(today)

  // challenges and friends only exist with a backend, without one they just show a dash
  const online = challenges.available
  const toDo = challenges.active.filter((challenge) => !challenge.sentByMe)
  const answered = challenges.stats.finished + challenges.stats.missed
  const mealsPlanned = mealPlan
    ? DAYS.reduce((total, day) => total + Object.keys(mealPlan.days[day]?.meals ?? {}).length, 0)
    : 0

  const tiles = [
    { label: 'WORKOUTS LOGGED', value: stats.totalWorkouts.toLocaleString() },
    { label: 'CURRENT STREAK', value: `${stats.currentStreak} ${stats.currentStreak === 1 ? 'DAY' : 'DAYS'}` },
    { label: 'THIS WEEK', value: `${stats.workoutsThisWeek} / ${stats.plannedDaysPerWeek} PLANNED` },
    { label: 'WEIGHT LIFTED', value: `${stats.totalWeightLbs.toLocaleString()} LBS` },
    { label: 'CHALLENGES DONE', value: online ? String(challenges.stats.finished) : '-' },
    {
      label: 'CHALLENGE SUCCESS',
      value: !online ? '-' : answered === 0 ? 'NONE YET' : `${Math.round((challenges.stats.finished / answered) * 100)}%`,
    },
    { label: 'POINTS FROM CHALLENGES', value: online ? String(challenges.stats.pointsEarned) : '-' },
    { label: 'FRIENDS', value: friends.available ? String(friends.friends.length) : '-' },
    { label: 'MEALS PLANNED', value: `${mealsPlanned} / ${DAYS.length * MEAL_TYPES.length}` },
  ]

  return (
    <div className="progress-tab">
      <section className="progress-rank">
        <div className="progress-rank-head">
          <div>
            <small>YOUR RANK</small>
            <strong className="progress-rank-name">{profileLoading ? '...' : rank.name.toUpperCase()}</strong>
          </div>
          <div className="progress-points">
            <strong>{profile.totalPoints.toLocaleString()}</strong>
            <small>POINTS</small>
          </div>
        </div>
        {rank.next ? (
          <>
            <div
              className="progress-meter"
              role="progressbar"
              aria-label={`Progress to ${rank.next}`}
              aria-valuemin={0}
              aria-valuemax={POINTS_PER_DIVISION}
              aria-valuenow={rank.pointsIn}
            >
              <div className="progress-meter-fill" style={{ width: `${(rank.pointsIn / POINTS_PER_DIVISION) * 100}%` }} />
            </div>
            <small>
              {rank.pointsIn} / {POINTS_PER_DIVISION} · {rank.pointsToNext} MORE TO {rank.next.toUpperCase()}
            </small>
          </>
        ) : (
          <small>TOP RANK. NOTHING LEFT TO CLIMB.</small>
        )}
        <small className="recipe-muted">Finish challenges your friends send you to earn points.</small>
      </section>

      <section>
        <h2>STATS</h2>
        <ul className="profile-stats">
          {tiles.map((tile) => (
            <li key={tile.label} className="profile-stat">
              <small>{tile.label}</small>
              <strong>{tile.value}</strong>
            </li>
          ))}
        </ul>
      </section>

      <section>
        <h2>WORKOUTS PER WEEK</h2>
        <WorkoutsChart weeks={weeks} />
      </section>

      <section>
        <h2>THIS WEEK</h2>
        <ol className="week-grid">
          {DAYS.map((day, i) => {
            const date = addDays(monday, i)
            const workout = plan.days[day]
            const logged = logs[date]
            const meals = mealPlan?.days[day]
            const mealCount = Object.keys(meals?.meals ?? {}).length
            const isToday = day === dayOf(today)
            return (
              <li key={day} className={`day-card${isToday ? ' day-card--today' : ''}`}>
                <div className="day-card-label">
                  {dayLabel(day)}
                  {isToday && <span> · TODAY</span>}
                </div>
                <small className="day-card-detail">WORKOUT</small>
                {logged ? (
                  <strong>{logged.workout.name} · DONE</strong>
                ) : workout ? (
                  <strong>{workout.name}</strong>
                ) : (
                  <strong className="day-card-rest">REST</strong>
                )}
                <small className="day-card-detail">MEALS</small>
                {mealCount > 0 ? (
                  <strong>
                    {mealCount} PLANNED · {meals?.calories} CAL
                  </strong>
                ) : (
                  <strong className="day-card-rest">NONE PLANNED</strong>
                )}
              </li>
            )
          })}
        </ol>
      </section>

      {online && (
        <section>
          <h2>CHALLENGES TO FINISH</h2>
          {toDo.length === 0 ? (
            <p className="recipe-muted">Nothing to do right now. Check the Challenges tab for new ones.</p>
          ) : (
            <ul className="profile-stats">
              {toDo.map((challenge) => (
                <li key={challenge.challengeId} className="profile-stat">
                  <small>
                    FROM {challenge.fromUsername.toUpperCase()} · {timeLeft(challenge.deadline).toUpperCase()}
                  </small>
                  <strong>{challenge.description}</strong>
                  <small>+{challenge.pointValue} POINTS</small>
                </li>
              ))}
            </ul>
          )}
        </section>
      )}
    </div>
  )
}

export default ProgressTab
