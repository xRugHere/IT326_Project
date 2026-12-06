import { useState } from 'react'
import PixelButton from '../pixel/PixelButton'
import { GOALS, GOAL_INFO } from '../../workouts/types'
import type { FitnessGoal } from '../../workouts/types'

type GoalPickerProps = {
  weekLabel: string
  current: FitnessGoal | null
  suggested: FitnessGoal | null // last week's goal, picked by default if this week has none yet
  onSave: (goal: FitnessGoal) => void
  onCancel: () => void
}

// screen for picking this week's fitness goal (SRS 3.1.24)
function GoalPicker({ weekLabel, current, suggested, onSave, onCancel }: GoalPickerProps) {
  const [picked, setPicked] = useState<FitnessGoal | null>(current ?? suggested)
  const [problem, setProblem] = useState('')

  function handleSave() {
    if (!picked) {
      setProblem('Pick a goal')
      return
    }
    onSave(picked)
  }

  return (
    <div className="goal-picker">
      <h2>{current ? "CHANGE THIS WEEK'S GOAL" : "SET THIS WEEK'S GOAL"}</h2>
      <p className="goal-note">{weekLabel}</p>

      <div className="goal-options">
        {GOALS.map((goal) => (
          <button
            key={goal}
            type="button"
            className={`goal-option${picked === goal ? ' goal-option--picked' : ''}`}
            aria-pressed={picked === goal}
            onClick={() => {
              setPicked(goal)
              setProblem('')
            }}
          >
            <strong>{GOAL_INFO[goal].label}</strong>
            <small>{GOAL_INFO[goal].description}</small>
          </button>
        ))}
      </div>

      {!current && suggested && <p className="goal-note">Last week's goal is picked, change it or keep it.</p>}
      {problem && <p className="px-error workout-problems">{problem}</p>}

      <div className="workout-actions">
        <PixelButton label="SAVE GOAL" variant="primary" onClick={handleSave} />
        <PixelButton label="CANCEL" onClick={onCancel} />
      </div>
    </div>
  )
}

export default GoalPicker
