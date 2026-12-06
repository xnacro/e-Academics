import { useSyncExternalStore } from 'react'
import { LoginPage } from './pages/LoginPage'
import { RegisterPage } from './pages/RegisterPage'
import { SessionPage } from './pages/SessionPage'
import { useGoogleSession } from './hooks/useGoogleSession'
import './auth.css'

function subscribe(listener) {
  window.addEventListener('hashchange', listener)
  return () => window.removeEventListener('hashchange', listener)
}
const currentRoute = () => window.location.hash

export function AuthRoutes() {
  const route = useSyncExternalStore(subscribe, currentRoute)
  const { session, dismiss } = useGoogleSession()
  if (session.status !== 'idle') return <SessionPage session={session} onDismiss={() => {
    window.location.hash = 'login'
    dismiss()
  }}/>
  if (route === '#register' || route === '#verify') return <RegisterPage verify={route === '#verify'}/>
  return <LoginPage/>
}
