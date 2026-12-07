import { addDays, shortDate, todayIso, weekStart } from '../workouts/types'
import type { WorkoutLog } from '../workouts/types'

// same rules as Rank.forPoints on the backend: Bronze, Silver, Gold, Platinum, Diamond each have
// divisions III, II, I of 200 points, then Demon from 3000 up
const TIERS = ['Bronze', 'Silver', 'Gold', 'Platinum', 'Diamond', 'Demon']
const DIVISIONS_PER_TIER = 3
export const POINTS_PER_DIVISION = 200
const ROMAN = ['', 'I', 'II', 'III']

export type RankProgress = {
  name: string // "Gold II"
  next: string | null // the rank after this one, null once you're in Demon
  pointsIn: number // points earned inside this division, 0-199
  pointsToNext: number // 0 in Demon
}

function rankName(step: number): string {
  const ranked = (TIERS.length - 1) * DIVISIONS_PER_TIER
  if (step >= ranked) return TIERS[TIERS.length - 1]
  const tier = TIERS[Math.floor(step / DIVISIONS_PER_TIER)]
  return `${tier} ${ROMAN[DIVISIONS_PER_TIER - (step % DIVISIONS_PER_TIER)]}`
}

export function rankProgress(totalPoints: number): RankProgress {
  const points = Math.max(0, totalPoints)
  const step = Math.floor(points / POINTS_PER_DIVISION)
  const ranked = (TIERS.length - 1) * DIVISIONS_PER_TIER
  if (step >= ranked) return { name: rankName(step), next: null, pointsIn: 0, pointsToNext: 0 }
  const pointsIn = points - step * POINTS_PER_DIVISION
  return { name: rankName(step), next: rankName(step + 1), pointsIn, pointsToNext: POINTS_PER_DIVISION - pointsIn }
}

export type WeekCount = { weekOf: string; label: string; workouts: number }

// workouts logged in each of the last `weeks` weeks (monday to sunday), oldest first, this week last
export function workoutsPerWeek(logs: Record<string, WorkoutLog>, weeks = 8): WeekCount[] {
  const thisWeek = weekStart(todayIso())
  const counts = new Map<string, number>()
  for (const log of Object.values(logs)) {
    const monday = weekStart(log.date)
    counts.set(monday, (counts.get(monday) ?? 0) + 1)
  }
  return Array.from({ length: weeks }, (_, i) => {
    const weekOf = addDays(thisWeek, (i - weeks + 1) * 7)
    return { weekOf, label: shortDate(weekOf), workouts: counts.get(weekOf) ?? 0 }
  })
}
