import { useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import PixelButton from '../pixel/PixelButton'
import { TAG_MAX_LENGTH, tagOf } from '../../friends/types'
import type { Friend } from '../../friends/types'
import { useFriends } from '../../friends/useFriends'
import type { ActionResult } from '../../friends/useFriends'

function FriendsTab() {
  const { available, loading, error: loadError, myTag, friends, incoming, sent, sendRequest, acceptRequest, denyRequest, removeFriend } =
    useFriends()
  const [tag, setTag] = useState('')
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false) // one thing at a time so a double click doesn't send twice

  // runs a friend action and shows how it went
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
    if (!tag.trim()) {
      setMessage('')
      setError('Enter a friend tag like Marcos#0001')
      return
    }
    if (await act(() => sendRequest(tag))) setTag('')
  }

  if (!available) return <p>Friends need the backend running. Set VITE_API_URL to use them.</p>
  if (loading) return <p>LOADING YOUR FRIENDS...</p>
  if (loadError) return <p className="px-error">{loadError}</p>

  return (
    <div className="friends-tab">
      <div className="friends-toolbar">
        <h2>ADD A FRIEND</h2>
        <p className="friend-code">
          YOUR FRIEND TAG: <strong>{myTag}</strong>
        </p>
      </div>

      <form className="friends-add" onSubmit={handleSend}>
        <label className="px-field">
          FRIEND TAG
          <input
            className="px-input"
            value={tag}
            placeholder="e.g. Marcos#0001"
            maxLength={TAG_MAX_LENGTH + 4}
            onChange={(e) => setTag(e.target.value)}
          />
        </label>
        <PixelButton type="submit" label={busy ? 'WORKING...' : 'SEND REQUEST'} variant="primary" />
      </form>

      {error && <p className="px-error friends-error">{error}</p>}
      {message && <p role="status">{message}</p>}

      <section>
        <h2>FRIEND REQUESTS ({incoming.length})</h2>
        <FriendList people={incoming} empty="No friend requests right now.">
          {(person) => (
            <>
              <PixelButton label="ACCEPT" variant="primary" onClick={() => void act(() => acceptRequest(person))} />
              <PixelButton label="DENY" variant="danger" onClick={() => void act(() => denyRequest(person))} />
            </>
          )}
        </FriendList>
      </section>

      <section>
        <h2>MY FRIENDS ({friends.length})</h2>
        <FriendList people={friends} empty="No friends yet. Share your friend tag to get started.">
          {(person) => <PixelButton label="REMOVE" variant="danger" onClick={() => void act(() => removeFriend(person))} />}
        </FriendList>
      </section>

      {sent.length > 0 && (
        <section>
          <h2>SENT REQUESTS ({sent.length})</h2>
          <FriendList people={sent} empty="">
            {() => <small className="friend-waiting">WAITING...</small>}
          </FriendList>
        </section>
      )}
    </div>
  )
}

type FriendListProps = {
  people: Friend[]
  empty: string
  children: (person: Friend) => ReactNode
}

// grid of friend cards, children renders the buttons on each card
function FriendList({ people, empty, children }: FriendListProps) {
  if (people.length === 0) return <p>{empty}</p>
  return (
    <ul className="friend-grid">
      {people.map((person) => (
        <li key={person.accountId} className="friend-card">
          <strong>{person.username}</strong>
          <small>{tagOf(person)}</small>
          <small>
            {person.rank} · {person.totalPoints} PTS
          </small>
          <div className="friend-actions">{children(person)}</div>
        </li>
      ))}
    </ul>
  )
}

export default FriendsTab
