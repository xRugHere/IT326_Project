import { auth } from './firebase'

// the backend's address, from VITE_API_URL (frontend/.env locally, the vercel settings when deployed).
// left out = no backend, so the hooks keep everything in the browser like before
const API_URL = (import.meta.env.VITE_API_URL ?? '').trim().replace(/\/+$/, '')

export const hasBackend = API_URL !== ''

// an error the backend sent back. message is the backend's own text, like "Count must be 1-5"
export class ApiError extends Error {
  readonly status: number

  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

type Options = { method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'; body?: unknown }

/**
 * calls the backend as the signed in user, e.g. api<Recipe[]>('/api/recipes').
 * adds their firebase login token, sends and reads json, and throws an ApiError with the
 * backend's message when something goes wrong
 */
export async function api<T>(path: string, { method = 'GET', body }: Options = {}): Promise<T> {
  await auth.authStateReady() // right after a refresh firebase is still working out who's signed in
  const user = auth.currentUser
  if (!user) throw new ApiError(401, 'Sign in first')
  const token = await user.getIdToken()

  let response: Response
  try {
    response = await fetch(API_URL + path, {
      method,
      headers: {
        Authorization: `Bearer ${token}`,
        ...(body !== undefined && { 'Content-Type': 'application/json' }),
      },
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch {
    throw new ApiError(0, "Couldn't reach the server, try again in a bit")
  }

  const text = await response.text()
  let data: unknown
  try {
    data = text ? JSON.parse(text) : undefined
  } catch {
    data = undefined
  }

  if (!response.ok) {
    const message = (data as { message?: string } | undefined)?.message
    throw new ApiError(response.status, message || `Something went wrong (${response.status}), try again in a bit`)
  }
  return data as T
}

// what the backend says when someone signed in but hasn't set up their account yet
const NO_ACCOUNT = 'No BitFit account for this login yet'

// the backend puts every problem in one message split by "; ", this turns it back into a list
export function problemsFrom(error: unknown): string[] {
  if (error instanceof ApiError && error.message === NO_ACCOUNT) {
    return ['Set up your account on the Profile tab first']
  }
  if (error instanceof ApiError) return error.message.split('; ').filter(Boolean)
  return ['Something went wrong, try again in a bit']
}
