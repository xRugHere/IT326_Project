import { useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import PixelButton from '../pixel/PixelButton'
import { CHALLENGE_LIMITS, timeLeft } from '../../challenges/types'
import type { Challenge } from '../../challenges/types'
import { useChallenges } from '../../challenges/useChallenges'
import type { ActionResult } from '../../challenges/useChallenges'
import { useFriends } from '../../friends/useFriends'

const { description: DESCRIPTION, days: DAYS, points: POINTS } = CHALLENGE_LIMITS
const DAY_CHOICES = Array.from({ length: DAYS.max - DAYS.min + 1 }, (_, i) => DAYS.min + i)

// one sided challenges: you pick something for a friend to do, they accept it and press
// I FINISHED before the deadline to get the points
function ChallengesTab() {
  const challenges = useChallenges()
  const { friends, loading: friendsLoading } = useFriends()
  const [friendId, setFriendId] = useState('')
  const [description, setDescription] = useState('')
  const [days, setDays] = useState(3)
  const [points, setPoints] = useState('25')
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false) // one thing at a time so a double click doesn't send twice

  // runs a challenge action and shows how it went
  async function act(action: () => Promise<ActionResult>): Promise<boolean> {
    if (busy) return false
    setBusy(true)
    const result = await action()
    setBusy(false)
    setMessage(result.ok ? result.message : '')
    setError(result.ok ? '' : result.message)
    return result.ok
  }

  async function handleSend(e: FormEvent) {
    e.preventDefault()
    const found: string[] = []
    const text = description.trim()
    const pointValue = Number(points)
    if (!friendId) found.push('Pick a friend to challenge.')
    if (text.length < DESCRIPTION.min) found.push(`Describe the challenge in ${DESCRIPTION.min}-${DESCRIPTION.max} characters.`)
    if (!Number.isInteger(pointValue) || pointValue < POINTS.min || pointValue > POINTS.max) {
      found.push(`Points must be ${POINTS.min}-${POINTS.max}.`)
    }
    if (found.length > 0) {
      setMessage('')
      setError(found.join(' '))
      return
    }
    if (await act(() => challenges.send({ friendAccountId: friendId, description: text, days, points: pointValue }))) {
      setDescription('')
    }
  }

  if (!challenges.available) return <p>Challenges need the backend running. Set VITE_API_URL to use them.</p>
  if (challenges.loading) return <p>LOADING YOUR CHALLENGES...</p>
  if (challenges.error) return <p className="px-error">{challenges.error}</p>

  return (
    <div className="friends-tab">
      <h2>CHALLENGE A FRIEND</h2>
      {friendsLoading ? (
        <p>LOADING YOUR FRIENDS...</p>
      ) : friends.length === 0 ? (
        <p>Add some friends on the Friends tab first, then you can challenge them here.</p>
      ) : (
        <form className="friends-add" onSubmit={handleSend} noValidate>
          <label className="px-field">
            FRIEND
            <select className="px-input" value={friendId} onChange={(e) => setFriendId(e.target.value)}>
              <option value="">Pick a friend</option>
              {friends.map((friend) => (
                <option key={friend.accountId} value={friend.accountId}>
                  {friend.username}
                </option>
              ))}
            </select>
          </label>
          <label className="px-field">
            CHALLENGE
            <input
              className="px-input"
              value={description}
              placeholder="e.g. 50 push-ups"
              maxLength={DESCRIPTION.max}
              onChange={(e) => setDescription(e.target.value)}
            />
          </label>
          <label className="px-field challenge-small-field">
            DAYS
            <select className="px-input" value={days} onChange={(e) => setDays(Number(e.target.value))}>
              {DAY_CHOICES.map((choice) => (
                <option key={choice} value={choice}>
                  {choice}
                </option>
              ))}
            </select>
          </label>
          <label className="px-field challenge-small-field">
            POINTS
            <input
              className="px-input"
              type="number"
              min={POINTS.min}
              max={POINTS.max}
              value={points}
              onChange={(e) => setPoints(e.target.value)}
            />
          </label>
          <PixelButton type="submit" label={busy ? 'WORKING...' : 'SEND CHALLENGE'} variant="primary" />
        </form>
      )}

      {error && <p className="px-error friends-error">{error}</p>}
      {message && <p role="status">{message}</p>}

      <section>
        <h2>CHALLENGES YOU SENT ({challenges.sent.length})</h2>
        <ChallengeList items={challenges.sent} empty="You're not waiting on anyone right now.">
          {(challenge) => (
            <>
              <small className="friend-waiting">WAITING FOR {challenge.toUsername.toUpperCase()} TO ACCEPT</small>
              <PixelButton label="CANCEL" variant="danger" onClick={() => void act(() => challenges.cancel(challenge))} />
            </>
          )}
        </ChallengeList>
      </section>

      <section>
        <h2>ACTIVE CHALLENGES ({challenges.active.length})</h2>
        <ChallengeList items={challenges.active} empty="No active challenges.">
          {(challenge) =>
            challenge.sentByMe ? (
              <small className="friend-waiting">WAITING ON {challenge.toUsername.toUpperCase()} TO FINISH</small>
            ) : (
              <PixelButton label="I FINISHED" variant="primary" onClick={() => void act(() => challenges.complete(challenge))} />
            )
          }
        </ChallengeList>
      </section>

      <section>
        <h2>CHALLENGES SENT TO YOU ({challenges.incoming.length})</h2>
        <ChallengeList items={challenges.incoming} empty="No one has challenged you yet.">
          {(challenge) => (
            <>
              <PixelButton label="ACCEPT" variant="primary" onClick={() => void act(() => challenges.accept(challenge))} />
              <PixelButton label="DECLINE" variant="danger" onClick={() => void act(() => challenges.decline(challenge))} />
            </>
          )}
        </ChallengeList>
      </section>

      {challenges.recent.length > 0 && (
        <section>
          <h2>RECENT RESULTS</h2>
          <ChallengeList items={challenges.recent} empty="">
            {(challenge) => <small className="friend-waiting">{result(challenge)}</small>}
          </ChallengeList>
        </section>
      )}
    </div>
  )
}

// how a finished challenge turned out, from the point of view of whoever's looking
function result(challenge: Challenge): string {
  const doer = challenge.sentByMe ? challenge.toUsername.toUpperCase() : 'YOU'
  if (challenge.status === 'COMPLETED') return `${doer} FINISHED IT (+${challenge.pointValue} PTS)`
  if (challenge.status === 'DECLINED') return `${doer} DECLINED`
  return "TIME RAN OUT"
}

type ChallengeListProps = {
  items: Challenge[]
  empty: string
  children: (challenge: Challenge) => ReactNode
}

// grid of challenge cards, children renders the buttons on each card
function ChallengeList({ items, empty, children }: ChallengeListProps) {
  if (items.length === 0) return <p>{empty}</p>
  const open = (c: Challenge) => c.status === 'PENDING' || c.status === 'ACTIVE'
  return (
    <ul className="friend-grid">
      {items.map((challenge) => (
        <li key={challenge.challengeId} className="friend-card">
          <strong>{challenge.description}</strong>
          <small>{challenge.sentByMe ? `FOR ${challenge.toUsername}` : `FROM ${challenge.fromUsername}`}</small>
          <small>
            {challenge.pointValue} PTS{open(challenge) && ` · ${timeLeft(challenge.deadline)}`}
          </small>
          <div className="friend-actions">{children(challenge)}</div>
        </li>
      ))}
    </ul>
  )
}

export default ChallengesTab
