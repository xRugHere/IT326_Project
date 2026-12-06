import { useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import PixelButton from '../pixel/PixelButton'
import { FRIEND_CODE_LENGTH } from '../../friends/types'
import type { Friend } from '../../friends/types'
import { useFriends } from '../../friends/useFriends'

function FriendsTab() {
  const { myFriendCode, friends, incoming, sent, sendRequest, acceptRequest, denyRequest, removeFriend } = useFriends()
  const [code, setCode] = useState('')
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')

  function show(text: string) {
    setError('')
    setMessage(text)
  }

  function handleSend(e: FormEvent) {
    e.preventDefault()
    const result = sendRequest(code)
    if (result.ok) {
      setCode('')
      show(result.message)
    } else {
      setMessage('')
      setError(result.message)
    }
  }

  return (
    <div className="friends-tab">
      <div className="friends-toolbar">
        <h2>ADD A FRIEND</h2>
        <p className="friend-code">
          YOUR FRIEND CODE: <strong>{myFriendCode}</strong>
        </p>
      </div>

      <form className="friends-add" onSubmit={handleSend}>
        <label className="px-field">
          FRIEND CODE
          <input
            className="px-input"
            value={code}
            placeholder="e.g. CASEY234"
            maxLength={FRIEND_CODE_LENGTH + 4}
            onChange={(e) => setCode(e.target.value)}
          />
        </label>
        <PixelButton type="submit" label="SEND REQUEST" variant="primary" />
      </form>

      {error && <p className="px-error friends-error">{error}</p>}
      {message && <p role="status">{message}</p>}

      <section>
        <h2>FRIEND REQUESTS ({incoming.length})</h2>
        <FriendList people={incoming} empty="No friend requests right now.">
          {(person) => (
            <>
              <PixelButton
                label="ACCEPT"
                variant="primary"
                onClick={() => {
                  acceptRequest(person.accountId)
                  show(`You and ${person.username} are now friends.`)
                }}
              />
              <PixelButton
                label="DENY"
                variant="danger"
                onClick={() => {
                  denyRequest(person.accountId)
                  show(`Request from ${person.username} denied.`)
                }}
              />
            </>
          )}
        </FriendList>
      </section>

      <section>
        <h2>MY FRIENDS ({friends.length})</h2>
        <FriendList people={friends} empty="No friends yet. Share your friend code to get started.">
          {(person) => (
            <PixelButton
              label="REMOVE"
              variant="danger"
              onClick={() => {
                removeFriend(person.accountId)
                show(`${person.username} removed from your friends.`)
              }}
            />
          )}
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
