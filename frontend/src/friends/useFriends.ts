import { useEffect, useState } from 'react'
import { FRIEND_CODE_LENGTH, normalizeFriendCode } from './types'
import type { Friend } from './types'

// TODO: swap localStorage and the demo users for the backend once it runs:
//   GET /api/friends, GET /api/friends/requests, GET /api/friends/requests/sent,
//   POST /api/friends/requests {friendCode}, POST /api/friends/requests/{id}/accept and /deny,
//   DELETE /api/friends/{id}, and the friend code from GET /api/accounts/me
// components only use this hook so nothing else has to change

const FRIENDS_KEY = 'bitfit.friends'

// fake users to test with until real accounts come from the backend
const DEMO_USERS: (Friend & { friendCode: string })[] = [
  { accountId: 'demo-brady', username: 'brady', friendCode: 'BRADY234', totalPoints: 640, rank: 'Silver' },
  { accountId: 'demo-alex', username: 'alex', friendCode: 'ALEX2345', totalPoints: 410, rank: 'Silver' },
  { accountId: 'demo-marcos', username: 'marcos', friendCode: 'MARCOS23', totalPoints: 150, rank: 'Bronze' },
  { accountId: 'demo-casey', username: 'casey_cardio', friendCode: 'CASEY234', totalPoints: 980, rank: 'Gold' },
  { accountId: 'demo-taylor', username: 'taylor_yoga', friendCode: 'TAYLOR23', totalPoints: 220, rank: 'Bronze' },
]

// same lists the backend keeps in AccountProfile, plus the requests this user sent
type FriendsState = {
  myFriendCode: string
  friendIds: string[]
  pendingRequestIds: string[] // people who sent this user a request
  sentRequestIds: string[] // people this user sent a request to
}

export type SendResult = { ok: boolean; message: string }

const CODE_CHARS = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789' // no 0/O or 1/I so codes are easy to read

function newFriendCode(): string {
  let code = ''
  for (let i = 0; i < FRIEND_CODE_LENGTH; i++) {
    code += CODE_CHARS[Math.floor(Math.random() * CODE_CHARS.length)]
  }
  return code
}

function startingState(): FriendsState {
  return {
    myFriendCode: newFriendCode(),
    friendIds: ['demo-brady'],
    pendingRequestIds: ['demo-alex', 'demo-marcos'],
    sentRequestIds: [],
  }
}

function load(): FriendsState {
  try {
    const saved = localStorage.getItem(FRIENDS_KEY)
    return saved ? (JSON.parse(saved) as FriendsState) : startingState()
  } catch {
    return startingState()
  }
}

function store(value: FriendsState) {
  try {
    localStorage.setItem(FRIENDS_KEY, JSON.stringify(value))
  } catch {
    // storage can be blocked (private windows), the data just won't stick after a refresh
  }
}

function toFriends(ids: string[]): Friend[] {
  return ids
    .map((id) => DEMO_USERS.find((user) => user.accountId === id))
    .filter((user): user is Friend & { friendCode: string } => Boolean(user))
    .map(({ accountId, username, totalPoints, rank }) => ({ accountId, username, totalPoints, rank }))
}

const without = (ids: string[], id: string) => ids.filter((other) => other !== id)

export function useFriends() {
  const [state, setState] = useState<FriendsState>(load)

  useEffect(() => store(state), [state])

  // same rules as FriendService.sendRequest on the backend
  function sendRequest(friendCode: string): SendResult {
    const code = normalizeFriendCode(friendCode)
    if (!code) return { ok: false, message: 'Enter a friend code' }
    if (code === state.myFriendCode) return { ok: false, message: "You can't add yourself" }

    const user = DEMO_USERS.find((demo) => demo.friendCode === code)
    if (!user) return { ok: false, message: 'No user has that friend code' }
    if (state.friendIds.includes(user.accountId)) return { ok: false, message: "You're already friends" }
    if (state.sentRequestIds.includes(user.accountId)) return { ok: false, message: 'Friend request already sent' }

    if (state.pendingRequestIds.includes(user.accountId)) {
      // they already sent us one, so sending one back just accepts theirs
      acceptRequest(user.accountId)
      return { ok: true, message: `You and ${user.username} are now friends.` }
    }
    setState((current) => ({ ...current, sentRequestIds: [...current.sentRequestIds, user.accountId] }))
    return { ok: true, message: `Friend request sent to ${user.username}.` }
  }

  function acceptRequest(accountId: string) {
    setState((current) => ({
      ...current,
      pendingRequestIds: without(current.pendingRequestIds, accountId),
      friendIds: current.friendIds.includes(accountId) ? current.friendIds : [...current.friendIds, accountId],
    }))
  }

  function denyRequest(accountId: string) {
    setState((current) => ({ ...current, pendingRequestIds: without(current.pendingRequestIds, accountId) }))
  }

  function removeFriend(accountId: string) {
    setState((current) => ({ ...current, friendIds: without(current.friendIds, accountId) }))
  }

  return {
    myFriendCode: state.myFriendCode,
    friends: toFriends(state.friendIds),
    incoming: toFriends(state.pendingRequestIds),
    sent: toFriends(state.sentRequestIds),
    sendRequest,
    acceptRequest,
    denyRequest,
    removeFriend,
  }
}
