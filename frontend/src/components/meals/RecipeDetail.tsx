import PixelButton from '../pixel/PixelButton'
import Macros from './Macros'
import { nutritionOf, perServing } from '../../meals/types'
import type { Recipe } from '../../meals/types'

type RecipeDetailProps = {
  recipe: Recipe
  onBack: () => void
  onEdit?: () => void // only for your own recipes
  onCopy?: () => void // only for built-ins, since those can't be edited
  onDelete?: () => void
}

function RecipeDetail({ recipe, onBack, onEdit, onCopy, onDelete }: RecipeDetailProps) {
  const total = nutritionOf(recipe.ingredients)

  return (
    <div className="recipe-detail">
      <div className="workouts-toolbar">
        <h2>{recipe.name}</h2>
        <PixelButton label="BACK" onClick={onBack} />
      </div>

      <p className="recipe-muted">
        {recipe.mealType.toUpperCase()} · {recipe.servings} {recipe.servings === 1 ? 'SERVING' : 'SERVINGS'}
        {recipe.minutes > 0 && ` · ${recipe.minutes} MIN`}
        {recipe.ownerAccountId === null && ' · BUILT-IN'}
      </p>

      {recipe.tags.length > 0 && (
        <ul className="profile-tags">
          {recipe.tags.map((tag) => (
            <li key={tag}>{tag}</li>
          ))}
        </ul>
      )}

      <div className="recipe-totals">
        <p>
          PER SERVING: <Macros nutrition={perServing(total, recipe.servings)} />
        </p>
        <p>
          WHOLE RECIPE: <Macros nutrition={total} />
        </p>
      </div>

      <section>
        <h2>INGREDIENTS</h2>
        <div className="ingredient-scroll">
          <table className="set-table ingredient-table">
            <thead>
              <tr>
                <th>AMOUNT</th>
                <th>FOOD</th>
                <th>CAL</th>
                <th>P</th>
                <th>C</th>
                <th>F</th>
              </tr>
            </thead>
            <tbody>
              {recipe.ingredients.map((item, i) => (
                <tr key={i}>
                  <td>
                    {item.amount} {item.unit}
                  </td>
                  <td>{item.name}</td>
                  <td>{item.calories}</td>
                  <td>{item.protein}</td>
                  <td>{item.carbs}</td>
                  <td>{item.fat}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      {recipe.steps.length > 0 && (
        <section>
          <h2>STEPS</h2>
          <ol className="recipe-step-list">
            {recipe.steps.map((step, i) => (
              <li key={i}>{step}</li>
            ))}
          </ol>
        </section>
      )}

      <div className="workout-actions">
        {onEdit && <PixelButton label="EDIT" variant="primary" onClick={onEdit} />}
        {onCopy && <PixelButton label="MAKE MY OWN COPY" variant="primary" onClick={onCopy} />}
        {onDelete && <PixelButton label="DELETE" variant="danger" onClick={onDelete} />}
      </div>
    </div>
  )
}

export default RecipeDetail
