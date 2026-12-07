import { Navigate, Route, Routes } from 'react-router-dom'
import PixelBackground from './components/pixel/PixelBackground'
import RequireLogin from './components/RequireLogin'
import LoginPage from './pages/LoginPage'
import MainPage from './pages/MainPage'

function App() {
  return (
    <>
      <PixelBackground />
      <Routes>
        <Route path="/" element={<LoginPage />} />
        <Route path="/main" element={<RequireLogin><MainPage /></RequireLogin>} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </>
  )
}

export default App
