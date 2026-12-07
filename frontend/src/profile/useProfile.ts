import { useSyncExternalStore } from 'react'
import { onAuthStateChanged } from 'firebase/auth'
import { auth } from '../firebase'
import { ApiError, api, hasBackend, problemsFrom } from '../api'
import type { Profile } from './types'

// with a backend: GET /api/accounts/me to load and PATCH /api/accounts/{id} to save. the first time
// someone signs in there's no account yet, so needsSetup is true and the profile tab asks for the
// 4 things POST /api/accounts needs (createAccount).
// without one (no VITE_API_URL): kept in the browser like before, points and rank stay at the start values.
// MainPage, ProfileTab and the meal suggestions all use this, so it's one shared copy instead of
// each one loading its own

const PROFILE_KEY = 'bitfit.profile'

// what GET /api/accounts/me sends, Profile is just the part the pages use. the backend sends null
// for things nobody's filled in yet (bio on a new account), so it goes through fromAccount first
type AccountResponse = Profile & { accountId: string }

// swaps the backend's nulls for the blanks the pages expect, e.g. bio null -> ''
function fromAccount(account: AccountResponse): Profile {
  return {
    ...account,
    bio: account.bio ?? '',
    allergies: account.allergies ?? [],
    dislikedFoods: account.dislikedFoods ?? [],
    favoriteFoods: account.favoriteFoods ?? [],
    dietaryRestrictions: account.dietaryRestrictions ?? [],
  }
}

type ProfileState = { profile: Profile; accountId: string | null; loading: boolean; error: string; needsSetup: boolean }

// what POST /api/accounts needs to make someone's account
export type NewAccount = { username: string; age: number; heightInches: number; weightLbs: number }

function startingProfile(): Profile {
  // starting username from the signed in email, e.g. "alex@x.com" -> "alex". they can change it on the profile tab
  const fromEmail = auth.currentUser?.email?.split('@')[0].replace(/[^A-Za-z0-9_]/g, '_').slice(0, 20)
  return {
    username: fromEmail && fromEmail.length >= 3 ? fromEmail : 'bitfit_user',
    profilePicture: null,
    bio: '',
    age: null,
    heightInches: null,
    weightLbs: null,
    allergies: [],
    dislikedFoods: [],
    favoriteFoods: [],
    dietaryRestrictions: [],
    totalPoints: 0,
    rank: 'Bronze',
    createdAt: Date.now(),
  }
}

function loadSaved(): Profile {
  try {
    const saved = localStorage.getItem(PROFILE_KEY)
    return saved ? { ...startingProfile(), ...(JSON.parse(saved) as Partial<Profile>) } : startingProfile()
  } catch {
    return startingProfile()
  }
}

function store(value: Profile) {
  try {
    localStorage.setItem(PROFILE_KEY, JSON.stringify(value))
  } catch {
    // storage can be blocked (private windows), the data just won't stick after a refresh
  }
}

// ---- the shared copy ----

let state: ProfileState | null = null // made the first time a page asks, so the signed in email is known by then
const listeners = new Set<() => void>()

function current(): ProfileState {
  if (!state) {
    state = hasBackend
      ? { profile: startingProfile(), accountId: null, loading: true, error: '', needsSetup: false }
      : { profile: loadSaved(), accountId: null, loading: false, error: '', needsSetup: false }
  }
  return state
}

function setState(change: Partial<ProfileState>) {
  state = { ...current(), ...change }
  listeners.forEach((listener) => listener())
}

let watching = false
let loadedFor: string | null = null // whose account is loaded (or loading), so it only loads once per login

function subscribe(listener: () => void) {
  listeners.add(listener)
  if (hasBackend && !watching) {
    watching = true
    // loads the account whenever someone signs in, including after a refresh
    onAuthStateChanged(auth, (user) => {
      if (user && user.uid !== loadedFor) {
        loadedFor = user.uid
        void loadAccount()
      } else if (!user) {
        loadedFor = null
        setState({ profile: startingProfile(), accountId: null, loading: true, error: '', needsSetup: false })
      }
    })
  }
  return () => {
    listeners.delete(listener)
  }
}

async function loadAccount() {
  setState({ loading: true, error: '', needsSetup: false })
  try {
    const account = await api<AccountResponse>('/api/accounts/me')
    setState({ profile: fromAccount(account), accountId: account.accountId, loading: false })
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) {
      // first time signing in, the profile tab asks for what the account needs
      setState({ profile: startingProfile(), loading: false, needsSetup: true })
      return
    }
    loadedFor = null // so it tries again next time
    setState({ loading: false, error: problemsFrom(error).join(' ') })
  }
}

/** makes their bitfit account the first time they sign in. resolves to an error message if it couldn't */
async function createAccount(fields: NewAccount): Promise<string | undefined> {
  try {
    const account = await api<AccountResponse>('/api/accounts', { method: 'POST', body: fields })
    setState({ profile: fromAccount(account), accountId: account.accountId, needsSetup: false, error: '' })
    return undefined
  } catch (error) {
    return problemsFrom(error).join('; ')
  }
}

/** only changes the fields you pass in. resolves to an error message if it couldn't save */
async function updateProfile(changes: Partial<Profile>): Promise<string | undefined> {
  if (!hasBackend) {
    const profile = { ...current().profile, ...changes }
    store(profile)
    setState({ profile })
    return undefined
  }
  const { accountId } = current()
  if (!accountId) return 'Your account is still loading, try again in a second'
  try {
    const account = await api<AccountResponse>(`/api/accounts/${accountId}`, { method: 'PATCH', body: changes })
    setState({ profile: fromAccount(account) })
    return undefined
  } catch (error) {
    return problemsFrom(error).join(' ')
  }
}

export function useProfile() {
  const { profile, loading, error, needsSetup } = useSyncExternalStore(subscribe, current)
  return { profile, loading, error, needsSetup, updateProfile, createAccount }
}
