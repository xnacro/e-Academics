import { useEffect, useState, useSyncExternalStore } from 'react'
import { AuthLayout } from '../../layouts/AuthLayout'
import { HomePage } from '../home/HomePage'
import { useGoogleSession } from './hooks/useGoogleSession'
import { LoginPage } from './pages/LoginPage'
import { RegisterPage } from './pages/RegisterPage'
import { SessionPage } from './pages/SessionPage'
import { loadProfile } from './services/accountApi'
import './auth.css'

const TOKEN_STORAGE_KEY = 'eacademics.auth.token'

function subscribe(listener) {
  window.addEventListener('hashchange', listener)
  return () => window.removeEventListener('hashchange', listener)
}
const currentRoute = () => window.location.hash

function readStoredToken() {
  try {
    return sessionStorage.getItem(TOKEN_STORAGE_KEY) || ''
  } catch {
    return ''
  }
}

function writeStoredToken(token) {
  try {
    if (token) sessionStorage.setItem(TOKEN_STORAGE_KEY, token)
    else sessionStorage.removeItem(TOKEN_STORAGE_KEY)
  } catch {
    // Ignore storage errors in restricted browsing modes.
  }
}

export function AuthRoutes() {
  const route = useSyncExternalStore(subscribe, currentRoute)
  const { session, retryProfile, dismiss } = useGoogleSession()
  const [completed, setCompleted] = useState(null)
  const [restored, setRestored] = useState(() => {
    const hasCallback = ['#google-complete', '#google-failed'].includes(window.location.hash)
    const savedToken = !hasCallback ? readStoredToken() : ''
    return savedToken ? { status: 'loading', token: savedToken, profile: null } : { status: 'none' }
  })

  useEffect(() => {
    if (restored.status !== 'loading' || !restored.token) return
    let active = true
    loadProfile(restored.token)
      .then(profile => {
        if (active) setRestored({ status: 'ready', token: restored.token, profile })
      })
      .catch(() => {
        writeStoredToken('')
        if (active) setRestored({ status: 'none' })
      })
    return () => { active = false }
  }, [restored.status, restored.token])

  useEffect(() => {
    if (session.status === 'ready' && session.token) {
      writeStoredToken(session.token)
    }
  }, [session.status, session.token])

  const finish = (token, _intent, profile = null) => {
    writeStoredToken(token)
    setCompleted({ token, profile })
  }

  function updateProfile(nextProfile) {
    if (completed) {
      setCompleted(current => ({ ...current, profile: nextProfile }))
      return
    }
    if (restored.status === 'ready') {
      setRestored(current => ({ ...current, profile: nextProfile }))
      return
    }
    if (session.status === 'ready') {
      setCompleted({ token: session.token, profile: nextProfile })
    }
  }

  function leave() {
    writeStoredToken('')
    window.location.hash = 'login'
    setCompleted(null)
    setRestored({ status: 'none' })
    dismiss()
  }

  // 1. Just-completed login/register in this tab
  if (completed) {
    return <HomePage
      token={completed.token}
      profile={completed.profile || {}}
      onProfileUpdated={updateProfile}
      onSignOut={leave}
    />
  }

  // 2. Google OAuth callback states
  if (session.status === 'ready') {
    if (!session.profile?.onboardingComplete) {
      return <AuthLayout mode="register">
        <RegisterPage
          key={session.token}
          googleToken={session.token}
          googleProfile={session.profile}
          onReady={finish}
          onCancel={leave}
        />
      </AuthLayout>
    }
    return <HomePage
      token={session.token}
      profile={session.profile}
      onProfileUpdated={updateProfile}
      onSignOut={leave}
    />
  }

  if (session.status !== 'idle') {
    return <AuthLayout mode={session.intent === 'register' ? 'register' : 'login'}>
      <SessionPage session={session} onRetryProfile={retryProfile} onDismiss={leave}/>
    </AuthLayout>
  }

  // 3. Restored active session from sessionStorage
  if (restored.status === 'loading') {
    return <AuthLayout mode="login">
      <div className="screen flow" role="status">
        <p>Loading your workspace…</p>
      </div>
    </AuthLayout>
  }

  if (restored.status === 'ready') {
    if (!restored.profile?.onboardingComplete) {
      return <AuthLayout mode="register">
        <RegisterPage
          key={restored.token}
          googleToken={restored.token}
          googleProfile={restored.profile}
          onReady={finish}
          onCancel={leave}
        />
      </AuthLayout>
    }
    return <HomePage
      token={restored.token}
      profile={restored.profile}
      onProfileUpdated={updateProfile}
      onSignOut={leave}
    />
  }

  // 4. Unauthenticated routes
  if (route === '#register') {
    return <AuthLayout mode="register">
      <RegisterPage key="email-register" onReady={finish} onCancel={leave}/>
    </AuthLayout>
  }

  return <AuthLayout mode="login">
    <LoginPage onLogin={({ accessToken, profile }) => finish(accessToken, 'login', profile)}/>
  </AuthLayout>
}
