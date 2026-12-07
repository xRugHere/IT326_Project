import { useEffect, useState } from 'react'
import { api, hasBackend, problemsFrom } from '../api'
import type { Friend, FriendsOverview, SendResult } from './types'

// friends all live on the backend (GET /api/friends and the request endpoints), every call sends
// back the whole friends page so the screen just swaps it in. without a backend (no VITE_API_URL)
// there's nobody to be friends with, so available is false and the tab says so

const EMPTY: FriendsOverview = { myTag: '', friends: [], incoming: [], sent: [] }

export type ActionResult = { ok: boolean; message: string }

export function useFriends() {
  const [overview, setOverview] = useState<FriendsOverview>(EMPTY)
  const [loading, setLoading] = useState(hasBackend)
  const [error, setError] = useState('')

  useEffect(() => {
    if (!hasBackend) return
    let cancelled = false // switched tabs before it loaded
    api<FriendsOverview>('/api/friends')
      .then((loaded) => !cancelled && setOverview(loaded))
      .catch((e) => !cancelled && setError(problemsFrom(e).join(' ')))
      .finally(() => !cancelled && setLoading(false))
    return () => {
      cancelled = true
    }
  }, [])

  // runs one of the calls below, swaps in the friends page it sends back, and says how it went
  async function run(call: () => Promise<{ page: FriendsOverview; message: string }>): Promise<ActionResult> {
    try {
      const { page, message } = await call()
      setOverview(page)
      return { ok: true, message }
    } catch (e) {
      return { ok: false, message: problemsFrom(e).join(' ') }
    }
  }

  const path = (accountId: string) => encodeURIComponent(accountId)

  function sendRequest(tag: string) {
    return run(async () => {
      const result = await api<SendResult>('/api/friends/requests', { method: 'POST', body: { tag: tag.trim() } })
      return { page: result.friends, message: `${result.message}.` }
    })
  }

  function acceptRequest(friend: Friend) {
    return run(async () => ({
      page: await api<FriendsOverview>(`/api/friends/requests/${path(friend.accountId)}/accept`, { method: 'POST' }),
      message: `You and ${friend.username} are now friends.`,
    }))
  }

  function denyRequest(friend: Friend) {
    return run(async () => ({
      page: await api<FriendsOverview>(`/api/friends/requests/${path(friend.accountId)}/deny`, { method: 'POST' }),
      message: `Request from ${friend.username} denied.`,
    }))
  }

  function removeFriend(friend: Friend) {
    return run(async () => ({
      page: await api<FriendsOverview>(`/api/friends/${path(friend.accountId)}`, { method: 'DELETE' }),
      message: `${friend.username} removed from your friends.`,
    }))
  }

  return {
    available: hasBackend,
    loading,
    error,
    myTag: overview.myTag,
    friends: overview.friends,
    incoming: overview.incoming,
    sent: overview.sent,
    sendRequest,
    acceptRequest,
    denyRequest,
    removeFriend,
  }
}
