import { useState } from 'react'
import type { FormEvent } from 'react'
import PixelButton from '../pixel/PixelButton'
import { BIO_MAX_LENGTH, LIMITS, USERNAME_PATTERN, cleanList } from '../../profile/types'
import type { Profile } from '../../profile/types'

type ProfileEditorProps = {
  profile: Profile
  onSave: (changes: Partial<Profile>) => Promise<string | undefined> // resolves to an error message if it couldn't save
  onCancel: () => void
}

type NumberField = keyof typeof LIMITS

const NUMBER_FIELDS: { field: NumberField; label: string }[] = [
  { field: 'age', label: 'AGE' },
  { field: 'heightInches', label: 'HEIGHT (INCHES)' },
  { field: 'weightLbs', label: 'WEIGHT (LBS)' },
]

const LIST_FIELDS = [
  { field: 'dietaryRestrictions', label: 'DIETARY RESTRICTIONS', placeholder: 'e.g. vegetarian, gluten-free' },
  { field: 'allergies', label: 'ALLERGIES', placeholder: 'e.g. peanuts, shellfish' },
  { field: 'favoriteFoods', label: 'FAVORITE FOODS', placeholder: 'e.g. chicken, rice, berries' },
  { field: 'dislikedFoods', label: 'DISLIKED FOODS', placeholder: 'e.g. mushrooms' },
] as const

type ListField = (typeof LIST_FIELDS)[number]['field']

// inputs stay as strings while editing so fields can be blank, they get checked and converted on save
function ProfileEditor({ profile, onSave, onCancel }: ProfileEditorProps) {
  const [username, setUsername] = useState(profile.username)
  const [bio, setBio] = useState(profile.bio)
  const [numbers, setNumbers] = useState<Record<NumberField, string>>({
    age: profile.age?.toString() ?? '',
    heightInches: profile.heightInches?.toString() ?? '',
    weightLbs: profile.weightLbs?.toString() ?? '',
  })
  const [lists, setLists] = useState<Record<ListField, string>>({
    dietaryRestrictions: profile.dietaryRestrictions.join(', '),
    allergies: profile.allergies.join(', '),
    favoriteFoods: profile.favoriteFoods.join(', '),
    dislikedFoods: profile.dislikedFoods.join(', '),
  })
  const [problems, setProblems] = useState<string[]>([])
  const [saving, setSaving] = useState(false)

  async function handleSave(e: FormEvent) {
    e.preventDefault()
    const found: string[] = []
    const name = username.trim()
    if (!USERNAME_PATTERN.test(name)) {
      found.push('Username must be 3-20 letters, numbers or underscores')
    }

    const converted = {} as Record<NumberField, number | null>
    for (const { field, label } of NUMBER_FIELDS) {
      const text = numbers[field].trim()
      if (!text) {
        converted[field] = null
        continue
      }
      const value = Number(text)
      const { min, max } = LIMITS[field]
      if (!Number.isFinite(value) || value < min || value > max) {
        found.push(`${label.charAt(0)}${label.slice(1).toLowerCase()} must be ${min}-${max}`)
      }
      converted[field] = value
    }

    setProblems(found)
    if (found.length > 0 || saving) return

    setSaving(true)
    const error = await onSave({
      username: name,
      bio: bio.trim(),
      ...converted,
      dietaryRestrictions: cleanList(lists.dietaryRestrictions),
      allergies: cleanList(lists.allergies),
      favoriteFoods: cleanList(lists.favoriteFoods),
      dislikedFoods: cleanList(lists.dislikedFoods),
    })
    setSaving(false)
    if (error) setProblems([error])
  }

  return (
    // noValidate so we show our own list of problems instead of the browser popups
    <form className="profile-editor" onSubmit={handleSave} noValidate>
      <h2>EDIT PROFILE</h2>

      <label className="px-field">
        USERNAME
        <input className="px-input" value={username} maxLength={20} onChange={(e) => setUsername(e.target.value)} />
      </label>

      <label className="px-field">
        BIO ({bio.length}/{BIO_MAX_LENGTH})
        <textarea
          className="px-input profile-bio-input"
          value={bio}
          maxLength={BIO_MAX_LENGTH}
          rows={3}
          placeholder="Tell your friends about your goals"
          onChange={(e) => setBio(e.target.value)}
        />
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

      <p className="profile-hint">Separate foods with commas. These will be used for meal plans.</p>
      {LIST_FIELDS.map(({ field, label, placeholder }) => (
        <label key={field} className="px-field">
          {label}
          <input
            className="px-input"
            value={lists[field]}
            placeholder={placeholder}
            onChange={(e) => setLists((current) => ({ ...current, [field]: e.target.value }))}
          />
        </label>
      ))}

      {problems.length > 0 && (
        <ul className="px-error workout-problems">
          {problems.map((problem) => (
            <li key={problem}>{problem}</li>
          ))}
        </ul>
      )}

      <div className="workout-actions">
        <PixelButton type="submit" label={saving ? 'SAVING...' : 'SAVE PROFILE'} variant="primary" />
        <PixelButton label="CANCEL" onClick={onCancel} />
      </div>
    </form>
  )
}

export default ProfileEditor
