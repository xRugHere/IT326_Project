import type { Nutrition } from '../../meals/types'

// "386 CAL · 38G PROTEIN · 45G CARBS · 6G FAT" on one line
function Macros({ nutrition, compact = false }: { nutrition: Nutrition; compact?: boolean }) {
  if (compact) {
    return (
      <span className="macros">
        {nutrition.calories} CAL · P {nutrition.protein}G · C {nutrition.carbs}G · F {nutrition.fat}G
      </span>
    )
  }
  return (
    <span className="macros">
      <strong>{nutrition.calories} CAL</strong> · {nutrition.protein}G PROTEIN · {nutrition.carbs}G CARBS · {nutrition.fat}G FAT
    </span>
  )
}

export default Macros
