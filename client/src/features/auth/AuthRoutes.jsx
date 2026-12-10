import { useEffect, useState, useSyncExternalStore } from 'react'
import { AuthLayout } from '../../layouts/AuthLayout'
import { AdminLoginScreen } from '../admin/components/AdminLoginScreen'
import { AdminPage } from '../admin/pages/AdminPage'
import { HomePage } from '../home/HomePage'
import { useGoogleSession } from './hooks/useGoogleSession'
import { LoginPage } from './pages/LoginPage'
import { RegisterPage } from './pages/RegisterPage'
import { SessionPage } from './pages/SessionPage'
import { loadProfile } from './services/accountApi'
import './auth.css'

const TOKEN_STORAGE_KEY = 'eacademics.auth.token'
const ADMIN_TOKEN_STORAGE_KEY = 'eacademics.admin.token'

function subscribe(listener) {
  window.addEventListener('hashchange', listener)
  return () => window.removeEventListener('hashchange', listener)
}
const currentRoute = () => window.location.hash

function readStorage(storage, key) {
  try {
    return storage.getItem(key) || ''
  } catch {
    return ''
  }
}

function writeStorage(storage, key, token) {
  try {
    if (token) storage.setItem(key, token)
    else storage.removeItem(key)
  } catch {
    // Ignore storage errors in restricted browsing modes.
  }
}

function AdminRoutes() {
  const [adminSession, setAdminSession] = useState(() => {
    const saved = readStorage(sessionStorage, ADMIN_TOKEN_STORAGE_KEY)
    return saved ? { token: saved, initialAccess: null } : null
  })

  function handleAdminLogin(auth) {
    writeStorage(sessionStorage, ADMIN_TOKEN_STORAGE_KEY, auth.accessToken)
    setAdminSession({ token: auth.accessToken, initialAccess: auth.admin || null })
  }

  function handleAdminSignOut() {
    writeStorage(sessionStorage, ADMIN_TOKEN_STORAGE_KEY, '')
    setAdminSession(null)
  }

  if (adminSession) {
    return (
      <AdminPage
        token={adminSession.token}
        initialAccess={adminSession.initialAccess}
        onSignOut={handleAdminSignOut}
      />
    )
  }
  return <AdminLoginScreen onLogin={handleAdminLogin}/>
}

function CampusRoutes() {
  const route = useSyncExternalStore(subscribe, currentRoute)
  const { session, retryProfile, dismiss } = useGoogleSession()
  const [completed, setCompleted] = useState(null)
  const [restored, setRestored] = useState(() => {
    const hasCallback = ['#google-complete', '#google-failed'].includes(window.location.hash)
    const savedToken = !hasCallback
      ? (readStorage(localStorage, TOKEN_STORAGE_KEY) || readStorage(sessionStorage, TOKEN_STORAGE_KEY))
      : ''
    return savedToken ? { status: 'loading', token: savedToken, profile: null } : { status: 'none' }
  })

  useEffect(() => {
    if (restored.status !== 'loading' || !restored.token) return
    let active = true
    loadProfile(restored.token)
      .then(profile => {
        writeStorage(localStorage, TOKEN_STORAGE_KEY, restored.token)
        writeStorage(sessionStorage, TOKEN_STORAGE_KEY, '')
        if (active) setRestored({ status: 'ready', token: restored.token, profile })
      })
      .catch(() => {
        writeStorage(localStorage, TOKEN_STORAGE_KEY, '')
        writeStorage(sessionStorage, TOKEN_STORAGE_KEY, '')
        if (active) setRestored({ status: 'none' })
      })
    return () => { active = false }
  }, [restored.status, restored.token])

  useEffect(() => {
    if (session.status === 'ready' && session.token) {
      writeStorage(localStorage, TOKEN_STORAGE_KEY, session.token)
    }
  }, [session.status, session.token])

  const finish = (token, _intent, profile = null) => {
    writeStorage(localStorage, TOKEN_STORAGE_KEY, token)
    writeStorage(sessionStorage, TOKEN_STORAGE_KEY, '')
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
    writeStorage(localStorage, TOKEN_STORAGE_KEY, '')
    writeStorage(sessionStorage, TOKEN_STORAGE_KEY, '')
    window.location.hash = 'login'
    setCompleted(null)
    setRestored({ status: 'none' })
    dismiss()
  }

  if (completed) {
    return <HomePage
      key={completed.token}
      token={completed.token}
      profile={completed.profile || {}}
      onProfileUpdated={updateProfile}
      onSignOut={leave}
    />
  }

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
      key={session.token}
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
      key={restored.token}
      token={restored.token}
      profile={restored.profile}
      onProfileUpdated={updateProfile}
      onSignOut={leave}
    />
  }

  if (route === '#register') {
    return <AuthLayout mode="register">
      <RegisterPage key="email-register" onReady={finish} onCancel={leave}/>
    </AuthLayout>
  }

  return <AuthLayout mode="login">
    <LoginPage onLogin={({ accessToken, profile }) => finish(accessToken, 'login', profile)}/>
  </AuthLayout>
}

export function AuthRoutes() {
  const isAdminRoute = window.location.pathname.replace(/\/+$/, '') === '/e-apple'
  return isAdminRoute ? <AdminRoutes/> : <CampusRoutes/>
}
