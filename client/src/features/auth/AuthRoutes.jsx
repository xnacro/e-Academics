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
  const { session, retryProfile, dismiss } = useGoogleSession()
  const [completed, setCompleted] = useState(null)

  const finish = (token, intent, profile = null) =>
    setCompleted({ status: 'ready', token, intent, profile })

  function leave() {
    window.location.hash = 'login'
    setCompleted(null)
    dismiss()
  }

  if (completed) {
    return <SessionPage session={completed} onDismiss={leave}/>
  }

  const needsGoogleOnboarding = session.status === 'ready' && !session.profile?.onboardingComplete
  if (needsGoogleOnboarding) {
    return <RegisterPage
      key={session.token}
      googleToken={session.token}
      googleProfile={session.profile}
      onReady={finish}
      onCancel={leave}
    />
  }

  if (session.status !== 'idle') {
    return <SessionPage session={session} onRetryProfile={retryProfile} onDismiss={leave}/>
  }

  if (route === '#register') {
    return <RegisterPage key="email-register" onReady={finish} onCancel={leave}/>
  }

  return <LoginPage onLogin={({ accessToken, profile }) => finish(accessToken, 'login', profile)}/>
}
