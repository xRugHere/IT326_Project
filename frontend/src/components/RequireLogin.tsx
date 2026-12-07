import { useEffect, useState } from 'react'
import type { ReactNode } from 'react'
import { Navigate } from 'react-router-dom'
import { onAuthStateChanged } from 'firebase/auth'
import type { User } from 'firebase/auth'
import { auth } from '../firebase'

// wraps pages you need to be signed in for. signed out -> back to the login page.
// firebase takes a moment after a refresh to work out who's signed in, so it shows nothing till then
// (otherwise a refresh would kick you out for a split second)
function RequireLogin({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null | undefined>(auth.currentUser ?? undefined) // undefined = still checking

  useEffect(() => onAuthStateChanged(auth, setUser), [])

  if (user === undefined) return null
  if (!user) return <Navigate to="/" replace />
  return <>{children}</>
}

export default RequireLogin
