import { useEffect, useState } from 'react'
import { api, hasBackend, problemsFrom } from '../api'
import type { Challenge, ChallengeResult, ChallengesOverview, NewChallenge } from './types'

// challenges all live on the backend (GET /api/challenges and the actions under it). every action
// sends back a message plus the whole challenges page, so the screen just swaps it in.
// without a backend (no VITE_API_URL) there's nobody to challenge, so available is false

const EMPTY: ChallengesOverview = {
  sent: [],
  active: [],
  incoming: [],
  recent: [],
  stats: { finished: 0, missed: 0, pointsEarned: 0, friendsFinished: 0 },
}

export type ActionResult = { ok: boolean; message: string }

export function useChallenges() {
  const [overview, setOverview] = useState<ChallengesOverview>(EMPTY)
  const [loading, setLoading] = useState(hasBackend)
  const [error, setError] = useState('')

  useEffect(() => {
    if (!hasBackend) return
    let cancelled = false // switched tabs before it loaded
    api<ChallengesOverview>('/api/challenges')
      .then((loaded) => !cancelled && setOverview(loaded))
      .catch((e) => !cancelled && setError(problemsFrom(e).join(' ')))
      .finally(() => !cancelled && setLoading(false))
    return () => {
      cancelled = true
    }
  }, [])

  // sends one action, swaps in the page it sends back and says how it went
  async function run(path: string, body?: NewChallenge): Promise<ActionResult> {
    try {
      const result = await api<ChallengeResult>(path, { method: 'POST', body })
      setOverview(result.challenges)
      return { ok: true, message: `${result.message}.` }
    } catch (e) {
      // the backend splits form problems with "; ", the form shows them as one line
      return { ok: false, message: problemsFrom(e).join(' ') }
    }
  }

  const act = (challenge: Challenge, action: 'accept' | 'decline' | 'cancel' | 'complete') =>
    run(`/api/challenges/${encodeURIComponent(challenge.challengeId)}/${action}`)

  return {
    available: hasBackend,
    loading,
    error,
    ...overview,
    send: (challenge: NewChallenge) => run('/api/challenges', challenge),
    accept: (challenge: Challenge) => act(challenge, 'accept'),
    decline: (challenge: Challenge) => act(challenge, 'decline'),
    cancel: (challenge: Challenge) => act(challenge, 'cancel'),
    complete: (challenge: Challenge) => act(challenge, 'complete'),
  }
}
