import { useState } from 'react'
import PixelButton from '../pixel/PixelButton'
import CreatePlanConfirm from './CreatePlanConfirm'
import GoalPicker from './GoalPicker'
import WeekView from './WeekView'
import WorkoutEditor from './WorkoutEditor'
import { createPlanForGoal } from '../../workouts/templates'
import { GOAL_INFO, addDays, dayOf, daysBetween, shortDate, todayIso, weekStart } from '../../workouts/types'
import type { Day, FitnessGoal } from '../../workouts/types'
import { useWeeklyPlan } from '../../workouts/useWeeklyPlan'

type View =
  | { kind: 'week' }
  | { kind: 'planDay'; day: Day }
  | { kind: 'logToday' }
  | { kind: 'goal' }
  | { kind: 'createPlan'; goal: FitnessGoal }

function WorkoutsTab() {
  const { plan, logs, goal, lastGoal, loading, error, setDayWorkout, replacePlan, clearDay, saveLog, latestLogs, setGoal } =
    useWeeklyPlan()
  const [view, setView] = useState<View>({ kind: 'week' })
  const [message, setMessage] = useState('')

  const date = todayIso()
  const today = dayOf(date)
  const todaysLog = logs[date]
  const monday = weekStart(date)
  const daysLeft = daysBetween(date, addDays(monday, 6))
  const weekLabel = `WEEK OF ${shortDate(monday)} - ${shortDate(addDays(monday, 6))}`
  const backToWeek = (text = '') => {
    setMessage(text)
    setView({ kind: 'week' })
  }
  const plannedDays = Object.keys(plan.days).length

  function applyTemplate(picked: FitnessGoal) {
    replacePlan(createPlanForGoal(picked))
    backToWeek(`Created a ${GOAL_INFO[picked].label} plan. Edit any day to fill in your weights.`)
  }

  // SRS 3.1.11, builds the week from this week's goal and only asks first if it would erase planned days
  function handleCreatePlan() {
    if (!goal) {
      setMessage("Set this week's goal first, the plan is built from it.")
    } else if (plannedDays === 0) {
      applyTemplate(goal)
    } else {
      setMessage('')
      setView({ kind: 'createPlan', goal })
    }
  }

  if (view.kind === 'planDay') {
    const planned = plan.days[view.day]
    return (
      <WorkoutEditor
        key={view.day}
        title={planned ? `EDIT ${view.day}` : `ADD WORKOUT · ${view.day}`}
        initial={planned}
        saveLabel="SAVE TO PLAN"
        onSave={(workout) => {
          setDayWorkout(view.day, workout)
          backToWeek(`${view.day} saved to your weekly plan.`)
        }}
        onCancel={() => backToWeek()}
        onClear={
          planned
            ? () => {
                clearDay(view.day)
                backToWeek(`${view.day} is now a rest day.`)
              }
            : undefined
        }
        clearLabel="MAKE REST DAY"
      />
    )
  }

  if (view.kind === 'logToday') {
    // Continue today's log if there is one, otherwise start from today's plan.
    return (
      <WorkoutEditor
        title={`TODAY'S WORKOUT · ${date}`}
        initial={todaysLog?.workout ?? plan.days[today]}
        saveLabel="SAVE WORKOUT"
        onSave={(workout) => {
          saveLog(date, workout)
          backToWeek('Workout saved for today. Nice work!')
        }}
        onCancel={() => backToWeek()}
      />
    )
  }

  if (view.kind === 'goal') {
    return (
      <GoalPicker
        weekLabel={weekLabel}
        current={goal}
        suggested={lastGoal}
        onSave={(picked) => {
          setGoal(picked)
          backToWeek(`This week's goal: ${GOAL_INFO[picked].label}.`)
        }}
        onCancel={() => backToWeek()}
      />
    )
  }

  if (view.kind === 'createPlan') {
    return (
      <CreatePlanConfirm
        goal={view.goal}
        newPlan={createPlanForGoal(view.goal)}
        plannedDays={plannedDays}
        onConfirm={() => applyTemplate(view.goal)}
        onCancel={() => backToWeek()}
      />
    )
  }

  if (loading) {
    return <p role="status">Loading your workouts...</p>
  }

  const history = latestLogs(5)

  return (
    <div className="workouts-tab">
      <section className="goal-box">
        <div className="goal-box-info">
          <small>THIS WEEK'S GOAL</small>
          <strong>{goal ? GOAL_INFO[goal].label : 'NOT PICKED YET'}</strong>
          <small>
            {weekLabel} · {daysLeft === 0 ? 'LAST DAY' : `${daysLeft} ${daysLeft === 1 ? 'DAY' : 'DAYS'} LEFT`}
          </small>
        </div>
        <div className="workout-actions">
          <PixelButton
            label={goal ? 'CHANGE GOAL' : 'SET GOAL'}
            variant={goal ? 'idle' : 'accent'}
            onClick={() => {
              setMessage('')
              setView({ kind: 'goal' })
            }}
          />
          <PixelButton label="CREATE PLAN" variant={goal ? 'accent' : 'idle'} onClick={handleCreatePlan} />
        </div>
      </section>

      <div className="workouts-toolbar">
        <h2>WEEKLY PLAN</h2>
        <PixelButton
          label={todaysLog ? "EDIT TODAY'S WORKOUT" : "START TODAY'S WORKOUT"}
          variant="accent"
          onClick={() => {
            setMessage('')
            setView({ kind: 'logToday' })
          }}
        />
      </div>

      {message && <p role="status">{message}</p>}
      {error && <p className="px-error">{error}</p>}

      <WeekView
        plan={plan}
        today={today}
        loggedToday={Boolean(todaysLog)}
        onEditDay={(day) => {
          setMessage('')
          setView({ kind: 'planDay', day })
        }}
      />

      <section>
        <h2>RECENT WORKOUTS</h2>
        {history.length === 0 ? (
          <p>No workouts saved yet.</p>
        ) : (
          <ul className="workout-history">
            {history.map((log) => (
              <li key={log.date}>
                <strong>
                  {log.date} · {log.workout.name}
                </strong>
                <ul>
                  {log.workout.exercises.map((exercise, i) => (
                    <li key={i}>
                      {exercise.name}: {exercise.sets.map((set) => `${set.weightLbs}×${set.reps}`).join(', ')}
                    </li>
                  ))}
                </ul>
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  )
}

export default WorkoutsTab
