// matches the backend AccountResponse (just what the profile page shows) so the same json works
// once GET /api/accounts/me is hooked up

export type Profile = {
  username: string
  profilePicture: string | null // image url, null shows the example picture
  bio: string
  age: number | null
  heightInches: number | null
  weightLbs: number | null
  allergies: string[]
  dislikedFoods: string[]
  favoriteFoods: string[]
  dietaryRestrictions: string[]
  totalPoints: number
  rank: string
  createdAt: number
}

export const BIO_MAX_LENGTH = 150

// same username rule the backend plans on: 3-20 letters, numbers or underscores
export const USERNAME_PATTERN = /^[A-Za-z0-9_]{3,20}$/

export const LIMITS = {
  age: { min: 13, max: 120 },
  heightInches: { min: 36, max: 96 },
  weightLbs: { min: 50, max: 700 },
} as const

// turns "eggs, Peanuts,  eggs," into ["eggs", "Peanuts"], trims it and drops blanks and repeats
export function cleanList(text: string): string[] {
  const seen = new Set<string>()
  const items: string[] = []
  for (const raw of text.split(',')) {
    const item = raw.trim()
    if (item && !seen.has(item.toLowerCase())) {
      seen.add(item.toLowerCase())
      items.push(item)
    }
  }
  return items
}

// 70 -> 5'10"
export function formatHeight(inches: number): string {
  return `${Math.floor(inches / 12)}'${Math.round(inches % 12)}"`
}
