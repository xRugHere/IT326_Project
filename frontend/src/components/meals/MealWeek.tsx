import PixelButton from '../pixel/PixelButton'
import { DAYS, dayLabel } from '../../workouts/types'
import type { Day } from '../../workouts/types'
import { MEAL_TYPES } from '../../meals/types'
import type { MealType, Recipe } from '../../meals/types'
import type { MealPlanView } from '../../meals/mealPlan'

type MealWeekProps = {
  plan: MealPlanView
  today?: Day
  // leave these out for a preview you can only look at (like a generated plan)
  onAdd?: (day: Day, meal: MealType) => void
  onRemove?: (day: Day, meal: MealType) => void
  onView?: (recipe: Recipe) => void
  busy?: boolean // a change is still saving, so clicks are ignored
}

// the week laid out like the workout week, each day has a spot for every meal plus that day's calories
function MealWeek({ plan, today, onAdd, onRemove, onView, busy = false }: MealWeekProps) {
  return (
    <ol className="week-grid meal-week">
      {DAYS.map((day) => {
        const dayPlan = plan.days[day]
        return (
          <li key={day} className={`day-card${day === today ? ' day-card--today' : ''}`}>
            <div className="day-card-label">
              {dayLabel(day)}
              {day === today && <span> · TODAY</span>}
            </div>
            <ul className="meal-slots">
              {MEAL_TYPES.map((meal) => {
                const planned = dayPlan?.meals[meal]
                return (
                  <li key={meal} className="meal-slot">
                    <small className="day-card-detail">{meal.toUpperCase()}</small>
                    {planned ? (
                      <>
                        {onView ? (
                          <button type="button" className="meal-slot-name" onClick={() => onView(planned.recipe)}>
                            {planned.recipe.name}
                          </button>
                        ) : (
                          <span className="meal-slot-name">{planned.recipe.name}</span>
                        )}
                        <small className="day-card-detail">{planned.perServing.calories} cal</small>
                        {onRemove && (
                          <PixelButton label="REMOVE" variant="danger" onClick={() => !busy && onRemove(day, meal)} />
                        )}
                      </>
                    ) : onAdd ? (
                      <PixelButton label="+ ADD" onClick={() => !busy && onAdd(day, meal)} />
                    ) : (
                      <span className="day-card-rest">-</span>
                    )}
                  </li>
                )
              })}
            </ul>
            <small>
              <strong>{dayPlan?.calories ?? 0} CAL</strong> · {dayPlan?.protein ?? 0}g protein
            </small>
          </li>
        )
      })}
    </ol>
  )
}

export default MealWeek
