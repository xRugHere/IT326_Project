import PixelButton from '../pixel/PixelButton'
import { DAYS, GOAL_INFO, dayLabel } from '../../workouts/types'
import type { FitnessGoal, WorkoutPlan } from '../../workouts/types'

type CreatePlanConfirmProps = {
  goal: FitnessGoal
  newPlan: WorkoutPlan
  plannedDays: number
  onConfirm: () => void
  onCancel: () => void
}

// shown before Create Workout Plan overwrites days the user already planned
function CreatePlanConfirm({ goal, newPlan, plannedDays, onConfirm, onCancel }: CreatePlanConfirmProps) {
  return (
    <div className="goal-picker">
      <h2>CREATE {GOAL_INFO[goal].label} PLAN?</h2>
      <p className="goal-note">
        This replaces your current plan ({plannedDays} planned {plannedDays === 1 ? 'day' : 'days'}). The new week will
        be:
      </p>

      <ul className="create-plan-preview">
        {DAYS.map((day) => (
          <li key={day}>
            <strong>{dayLabel(day)}</strong> {newPlan.days[day]?.name ?? 'REST'}
          </li>
        ))}
      </ul>

      <div className="workout-actions">
        <PixelButton label="REPLACE PLAN" variant="danger" onClick={onConfirm} />
        <PixelButton label="CANCEL" onClick={onCancel} />
      </div>
    </div>
  )
}

export default CreatePlanConfirm
