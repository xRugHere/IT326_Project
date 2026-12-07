import PixelButton from '../pixel/PixelButton'
import { DAYS, dayLabel } from '../../workouts/types'
import type { Day, Exercise, WorkoutPlan } from '../../workouts/types'

type WeekViewProps = {
  plan: WorkoutPlan
  today: Day
  loggedToday: boolean
  onEditDay: (day: Day) => void
}

// sets, reps and rest for one exercise, e.g. "4×8 · 90s rest" (SRS 3.1.29).
// if the sets have different reps they're listed out like "3 sets · 10/8/6 reps"
function exerciseDetails(exercise: Exercise) {
  const reps = exercise.sets.map((set) => set.reps)
  const sameReps = reps.every((r) => r === reps[0])
  const setsAndReps = sameReps ? `${reps.length}×${reps[0]}` : `${reps.length} sets · ${reps.join('/')} reps`
  return exercise.restSeconds === undefined ? setsAndReps : `${setsAndReps} · ${exercise.restSeconds}s rest`
}

function WeekView({ plan, today, loggedToday, onEditDay }: WeekViewProps) {
  return (
    <ol className="week-grid">
      {DAYS.map((day) => {
        const workout = plan.days[day]
        const sets = workout?.exercises.reduce((total, exercise) => total + exercise.sets.length, 0) ?? 0
        return (
          <li key={day} className={`day-card${day === today ? ' day-card--today' : ''}`}>
            <div className="day-card-label">
              {dayLabel(day)}
              {day === today && <span>{loggedToday ? ' · DONE' : ' · TODAY'}</span>}
            </div>
            {workout ? (
              <>
                <strong>{workout.name}</strong>
                <ul className="day-card-exercises">
                  {workout.exercises.map((exercise, i) => (
                    <li key={i}>
                      {exercise.name}
                      <small className="day-card-detail">{exerciseDetails(exercise)}</small>
                    </li>
                  ))}
                </ul>
                <small>
                  {workout.exercises.length} exercises · {sets} sets
                </small>
              </>
            ) : (
              <strong className="day-card-rest">REST</strong>
            )}
            {/* SRS 3.1.14 is triggered by an "Add Workout" button */}
            <PixelButton label={workout ? 'EDIT' : 'ADD WORKOUT'} onClick={() => onEditDay(day)} />
          </li>
        )
      })}
    </ol>
  )
}

export default WeekView
