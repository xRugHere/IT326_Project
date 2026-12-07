import { useState } from 'react'
import examplePicture from '../../assets/images/demon mode.png'
import PixelButton from '../pixel/PixelButton'
import AccountSetup from './AccountSetup'
import ProfileEditor from './ProfileEditor'
import { useFriends } from '../../friends/useFriends'
import { formatHeight } from '../../profile/types'
import { useProfile } from '../../profile/useProfile'
import { workoutStats } from '../../profile/stats'
import { useWeeklyPlan } from '../../workouts/useWeeklyPlan'

const POST_COUNT = 9

function ProfileTab() {
  const { profile, loading, error, needsSetup, updateProfile, createAccount } = useProfile()
  const { plan, logs, latestLogs } = useWeeklyPlan()
  const { friends, myFriendCode } = useFriends()
  const [editing, setEditing] = useState(false)
  const [message, setMessage] = useState('')

  // first sign in with a backend, nothing else works until their account exists
  if (needsSetup) {
    return (
      <AccountSetup
        suggestedUsername={profile.username}
        onCreate={async (account) => {
          const failed = await createAccount(account)
          if (!failed) setMessage('Account created. Add your food preferences so meal suggestions fit you.')
          return failed
        }}
      />
    )
  }

  if (editing) {
    return (
      <ProfileEditor
        profile={profile}
        onSave={async (changes) => {
          const failed = await updateProfile(changes)
          if (failed) return failed // stays open so they can fix it
          setEditing(false)
          setMessage('Profile saved.')
          return undefined
        }}
        onCancel={() => setEditing(false)}
      />
    )
  }

  const stats = workoutStats(logs, plan)
  const posts = latestLogs(POST_COUNT)
  const memberSince = new Date(profile.createdAt).toLocaleDateString(undefined, { month: 'short', year: 'numeric' })

  const statCards = [
    { label: 'CURRENT STREAK', value: `${stats.currentStreak} ${stats.currentStreak === 1 ? 'DAY' : 'DAYS'}` },
    { label: 'LONGEST STREAK', value: `${stats.longestStreak} ${stats.longestStreak === 1 ? 'DAY' : 'DAYS'}` },
    { label: 'THIS WEEK', value: `${stats.workoutsThisWeek} WORKOUTS` },
    { label: 'PLANNED DAYS', value: `${stats.plannedDaysPerWeek} / 7` },
    { label: 'TOTAL SETS', value: stats.totalSets.toLocaleString() },
    { label: 'TOTAL REPS', value: stats.totalReps.toLocaleString() },
    { label: 'WEIGHT LIFTED', value: `${stats.totalWeightLbs.toLocaleString()} LBS` },
    { label: 'FAVORITE EXERCISE', value: stats.favoriteExercise ?? '-' },
    {
      label: 'HEAVIEST LIFT',
      value: stats.heaviestLift ? `${stats.heaviestLift.weightLbs} LBS · ${stats.heaviestLift.exercise}` : '-',
    },
  ]

  const about = [
    { label: 'AGE', value: profile.age?.toString() },
    { label: 'HEIGHT', value: profile.heightInches ? formatHeight(profile.heightInches) : undefined },
    { label: 'WEIGHT', value: profile.weightLbs ? `${profile.weightLbs} LBS` : undefined },
    { label: 'FRIEND CODE', value: myFriendCode },
    { label: 'MEMBER SINCE', value: memberSince },
  ]

  const preferences = [
    { label: 'DIETARY RESTRICTIONS', items: profile.dietaryRestrictions },
    { label: 'ALLERGIES', items: profile.allergies },
    { label: 'FAVORITE FOODS', items: profile.favoriteFoods },
    { label: 'DISLIKED FOODS', items: profile.dislikedFoods },
  ]

  // only happens with a backend: their account is loading, or couldn't load
  if (loading) return <p className="recipe-muted">LOADING YOUR PROFILE...</p>
  if (error) return <p className="px-error">{error}</p>

  return (
    <div className="profile-tab">
      {/* centered header: big picture up top, name right under it, then counts, bio and the edit button */}
      <header className="profile-header">
        <div className="profile-avatar">
          <img src={profile.profilePicture ?? examplePicture} alt={`${profile.username}'s profile picture`} />
        </div>

        <h2 className="profile-username">{profile.username}</h2>
        <p className="profile-rank">RANK: {profile.rank.toUpperCase()}</p>

        {/* number on top, label under it, like instagram's posts/followers/following */}
        <ul className="profile-counts">
          <li>
            <strong>{stats.totalWorkouts}</strong>
            <small>WORKOUTS</small>
          </li>
          <li>
            <strong>{friends.length}</strong>
            <small>FRIENDS</small>
          </li>
          <li>
            <strong>{profile.totalPoints}</strong>
            <small>POINTS</small>
          </li>
        </ul>

        {profile.bio ? <p className="profile-bio">{profile.bio}</p> : <p className="profile-muted">No bio yet.</p>}

        <div className="profile-edit">
          <PixelButton
            label="EDIT PROFILE"
            onClick={() => {
              setMessage('')
              setEditing(true)
            }}
          />
        </div>
      </header>

      {message && <p role="status">{message}</p>}

      <section>
        <h2>STATISTICS</h2>
        <ul className="profile-stats">
          {statCards.map((card) => (
            <li key={card.label} className="profile-stat">
              <small>{card.label}</small>
              <strong>{card.value}</strong>
            </li>
          ))}
        </ul>
      </section>

      <section>
        <h2>ABOUT</h2>
        <dl className="profile-about">
          {about.map((row) => (
            <div key={row.label}>
              <dt>{row.label}</dt>
              <dd>{row.value ?? '-'}</dd>
            </div>
          ))}
        </dl>
      </section>

      <section>
        <h2>MEAL PREFERENCES</h2>
        <div className="profile-preferences">
          {preferences.map((group) => (
            <div key={group.label}>
              <small>{group.label}</small>
              {group.items.length === 0 ? (
                <p className="profile-muted">None</p>
              ) : (
                <ul className="profile-tags">
                  {group.items.map((item) => (
                    <li key={item}>{item}</li>
                  ))}
                </ul>
              )}
            </div>
          ))}
        </div>
      </section>

      <section>
        <h2>RECENT WORKOUTS</h2>
        {posts.length === 0 ? (
          <p className="profile-muted">No workouts logged yet. Start one from the Workouts tab.</p>
        ) : (
          <ul className="profile-posts">
            {posts.map((log) => {
              const sets = log.workout.exercises.reduce((total, exercise) => total + exercise.sets.length, 0)
              return (
                <li key={log.date} className="profile-post">
                  <small>{log.date}</small>
                  <strong>{log.workout.name}</strong>
                  <small>
                    {log.workout.exercises.length} exercises · {sets} sets
                  </small>
                </li>
              )
            })}
          </ul>
        )}
      </section>
    </div>
  )
}

export default ProfileTab
