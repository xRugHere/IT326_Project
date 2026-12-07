// matches FriendService on the backend (FriendView, FriendsOverview, SendResult) so the json lines up

// what a user sees about a friend or a friend request
export type Friend = {
  accountId: string
  username: string
  friendCode: string // the 4 digits, so their tag is username#friendCode
  totalPoints: number
  rank: string
}

// everything on the friends tab. incoming = requests people sent you, sent = ones you sent
export type FriendsOverview = {
  myTag: string // e.g. "Marcos#0001"
  friends: Friend[]
  incoming: Friend[]
  sent: Friend[]
}

// what POST /api/friends/requests sends back
export type SendResult = { message: string; friends: FriendsOverview }

// longest a tag can be: a 20 letter username, "#", 4 digits
export const TAG_MAX_LENGTH = 25

export const tagOf = (friend: Friend) => `${friend.username}#${friend.friendCode}`
