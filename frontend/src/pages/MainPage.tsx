import { useState } from 'react'
import NavBar, { navTabs } from '../components/NavBar'
import PixelPanel from '../components/pixel/PixelPanel'
import ChallengesTab from '../components/challenges/ChallengesTab'
import FriendsTab from '../components/friends/FriendsTab'
import MealsTab from '../components/meals/MealsTab'
import ProfileTab from '../components/profile/ProfileTab'
import WorkoutsTab from '../components/workouts/WorkoutsTab'
import { useProfile } from '../profile/useProfile'

// tabs that use the open layout (no title, no box, white column with faded sides)
// add more ids here once the other pages get restyled
const OPEN_LAYOUT_TABS = ['profile']
//import examplePicture from '../../assets/images/Rank1.png'
//import examplePicture2 from '../../assets/images/demon mode.png'
//import { useProfile } from '../profile/useProfile'





function MainPage() {
  const [active, setActive] = useState(navTabs[0].id)
  const activeTab = navTabs.find((tab) => tab.id === active) ?? navTabs[0]
  const open = OPEN_LAYOUT_TABS.includes(activeTab.id)
  const { profile } = useProfile()
  //const { profile } = useProfile()

  return (
    <div className="main-page">
      <NavBar active={active} onSelect={setActive} />

      <main className={`main-content${open ? ' main-content--open' : ''}`}>
        {!open && <h1>{activeTab.label}</h1>}
        <PixelPanel className={`main-panel${open ? ' main-panel--open' : ''}`}>
          {activeTab.id === 'workouts' ? (
            <WorkoutsTab />
          ) : activeTab.id === 'meals' ? (
            <MealsTab />
          ) : activeTab.id === 'friends' ? (
            <FriendsTab />
          ) : activeTab.id === 'challenges' ? (
            <ChallengesTab />
          ) : activeTab.id === 'profile' ? (
            <ProfileTab />
          ) : (
          <div className="content-placeholder">
             <p>MAIN PAGE CONTENT</p>
            <div>
              <p className = "px-panel" >
                { profile.totalPoints } points, { profile.rank } rank
              </p>
            </div>
          </div>
          )}
        </PixelPanel>
      </main>
    </div>
  )
}

export default MainPage
