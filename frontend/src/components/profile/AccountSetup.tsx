import { useState } from 'react'
import type { FormEvent } from 'react'
import PixelButton from '../pixel/PixelButton'
import { LIMITS, USERNAME_PATTERN } from '../../profile/types'
import type { NewAccount } from '../../profile/useProfile'

type AccountSetupProps = {
  suggestedUsername: string
  onCreate: (account: NewAccount) => Promise<string | undefined> // resolves to an error message if it couldn't
}

type NumberField = keyof typeof LIMITS

const NUMBER_FIELDS: { field: NumberField; label: string }[] = [
  { field: 'age', label: 'AGE' },
  { field: 'heightInches', label: 'HEIGHT (INCHES)' },
  { field: 'weightLbs', label: 'WEIGHT (LBS)' },
]

// shows up the first time someone signs in with a backend: the backend needs these 4 to make
// their bitfit account (POST /api/accounts). everything else can be filled in on edit profile after
function AccountSetup({ suggestedUsername, onCreate }: AccountSetupProps) {
  const [username, setUsername] = useState(suggestedUsername)
  const [numbers, setNumbers] = useState<Record<NumberField, string>>({ age: '', heightInches: '', weightLbs: '' })
  const [problems, setProblems] = useState<string[]>([])
  const [saving, setSaving] = useState(false)

  async function handleCreate(e: FormEvent) {
    e.preventDefault()
    const found: string[] = []
    const name = username.trim()
    if (!USERNAME_PATTERN.test(name)) found.push('Username must be 3-20 letters, numbers or underscores')

    const converted = {} as Record<NumberField, number>
    for (const { field, label } of NUMBER_FIELDS) {
      const value = Number(numbers[field].trim())
      const { min, max } = LIMITS[field]
      const pretty = `${label.charAt(0)}${label.slice(1).toLowerCase()}`
      if (!numbers[field].trim()) found.push(`${pretty} is required`)
      else if (!Number.isFinite(value) || value < min || value > max) found.push(`${pretty} must be ${min}-${max}`)
      converted[field] = value
    }

    setProblems(found)
    if (found.length > 0 || saving) return

    setSaving(true)
    const error = await onCreate({ username: name, ...converted })
    setSaving(false)
    if (error) setProblems(error.split('; '))
  }

  return (
    // noValidate so we show our own list of problems instead of the browser popups
    <form className="profile-editor" onSubmit={handleCreate} noValidate>
      <h2>SET UP YOUR ACCOUNT</h2>
      <p className="profile-hint">Just these to start. You can add a bio, picture and food preferences after.</p>

      <label className="px-field">
        USERNAME
        <input className="px-input" value={username} maxLength={20} onChange={(e) => setUsername(e.target.value)} />
      </label>

      <div className="profile-editor-row">
        {NUMBER_FIELDS.map(({ field, label }) => (
          <label key={field} className="px-field">
            {label}
            <input
              className="px-input"
              type="number"
              inputMode="decimal"
              min={LIMITS[field].min}
              max={LIMITS[field].max}
              value={numbers[field]}
              onChange={(e) => setNumbers((current) => ({ ...current, [field]: e.target.value }))}
            />
          </label>
        ))}
      </div>

      {problems.length > 0 && (
        <ul className="px-error workout-problems">
          {problems.map((problem) => (
            <li key={problem}>{problem}</li>
          ))}
        </ul>
      )}

      <div className="workout-actions">
        <PixelButton type="submit" label={saving ? 'CREATING...' : 'CREATE ACCOUNT'} variant="primary" />
      </div>
    </form>
  )
}

export default AccountSetup
