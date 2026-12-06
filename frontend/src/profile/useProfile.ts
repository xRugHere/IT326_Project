import { useEffect, useState } from 'react'
import { auth } from '../firebase'
import type { Profile } from './types'

// TODO: swap localStorage for the backend once it runs, GET /api/accounts/me to load and
// PATCH /api/accounts/{id} to save. components only use this hook so nothing else has to change
// points and rank stay at the starting values until the backend actually gives out points

const PROFILE_KEY = 'bitfit.profile'

function startingProfile(): Profile {
  // until accounts come from the backend, use the signed in email, e.g. "alex@x.com" -> "alex"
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

function load(): Profile {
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

export function useProfile() {
  const [profile, setProfile] = useState<Profile>(load)

  useEffect(() => store(profile), [profile])

  // only changes the fields you pass in, like the backend PATCH
  function updateProfile(changes: Partial<Profile>) {
    setProfile((current) => ({ ...current, ...changes }))
  }

  return { profile, updateProfile }
}
