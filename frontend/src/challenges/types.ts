// matches ChallengeService on the backend (ChallengeView, ChallengesOverview, ChallengeResult) so the json lines up

export type ChallengeStatus = 'PENDING' | 'ACTIVE' | 'COMPLETED' | 'DECLINED' | 'CANCELLED' | 'EXPIRED'

// one challenge card. sentByMe = you sent it, so your friend is the one who has to do it
export type Challenge = {
  challengeId: string
  description: string // what they have to do, e.g. "50 push-ups"
  pointValue: number
  deadline: number // ms since 1970
  status: ChallengeStatus
  fromAccountId: string
  fromUsername: string
  toAccountId: string
  toUsername: string
  sentByMe: boolean
}

// sent/incoming are still waiting to be accepted, recent is the last few that finished
export type ChallengesOverview = {
  sent: Challenge[]
  active: Challenge[]
  incoming: Challenge[]
  recent: Challenge[]
  stats: ChallengeStats
}

// all time totals for the progress page. finished/missed = ones sent to you that you did or ran out of time on,
// pointsEarned = from the ones you finished, friendsFinished = ones you sent that your friend did
export type ChallengeStats = { finished: number; missed: number; pointsEarned: number; friendsFinished: number }

// what every challenge action sends back
export type ChallengeResult = { message: string; challenges: ChallengesOverview }

// what POST /api/challenges needs
export type NewChallenge = { friendAccountId: string; description: string; days: number; points: number }

// same limits ChallengeHandler checks
export const CHALLENGE_LIMITS = {
  description: { min: 3, max: 100 },
  days: { min: 1, max: 7 },
  points: { min: 5, max: 100 },
} as const

// "2d 5h left", "3h left", "under 1h left" or "time's up"
export function timeLeft(deadline: number, now = Date.now()): string {
  const hours = Math.floor((deadline - now) / 3_600_000)
  if (deadline <= now) return "time's up"
  if (hours < 1) return 'under 1h left'
  if (hours < 24) return `${hours}h left`
  return `${Math.floor(hours / 24)}d ${hours % 24}h left`
}
