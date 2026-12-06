// matches the planned backend FriendResponse so the same json works once the api is hooked up

// what a user sees about a friend or a friend request
export type Friend = {
  accountId: string
  username: string
  totalPoints: number
  rank: string
}

export const FRIEND_CODE_LENGTH = 8

// friend codes ignore case and extra spaces
export function normalizeFriendCode(code: string): string {
  return code.trim().toUpperCase()
}
