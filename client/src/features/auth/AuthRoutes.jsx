import { useState, useSyncExternalStore } from 'react'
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
  const [completed, setCompleted] = useState(null)
  const finish = (token, intent) => setCompleted({ status: 'ready', token, intent })
  function leave() {
    window.location.hash = 'login'
    setCompleted(null)
    dismiss()
  }
  if (completed) return <SessionPage session={completed} onDismiss={leave}/>
  const googleSignup = session.status === 'ready' && session.intent === 'register'
  if (googleSignup || (session.status === 'idle' && ['#register', '#email', '#profile', '#verify'].includes(route))) {
    return <RegisterPage route={route} googleToken={googleSignup ? session.token : null} onReady={finish} onCancel={leave}/>
  }
  if (session.status !== 'idle') return <SessionPage session={session} onDismiss={leave}/>
  return <LoginPage onLogin={token => finish(token, 'login')}/>
}
