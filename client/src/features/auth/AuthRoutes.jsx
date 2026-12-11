import { useEffect, useState, useSyncExternalStore } from 'react'
import { AuthLayout } from '../../layouts/AuthLayout'
import { AdminLoginScreen } from '../admin/components/AdminLoginScreen'
import { AdminPage } from '../admin/pages/AdminPage'
import { HomePage } from '../home/HomePage'
import { useGoogleSession } from './hooks/useGoogleSession'
import { parseGoogleCallback } from './services/googleAuth'
import { WorkspaceLoader } from './components/WorkspaceLoader'
import { LoginPage } from './pages/LoginPage'
import { RegisterPage } from './pages/RegisterPage'
import { SessionPage } from './pages/SessionPage'
import { loadProfile } from './services/accountApi'
import { CONNECTION_WAIT_MESSAGE } from '../../services/httpClient'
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
    const saved =
      readStorage(localStorage, ADMIN_TOKEN_STORAGE_KEY) ||
      readStorage(sessionStorage, ADMIN_TOKEN_STORAGE_KEY)
    return saved ? { token: saved, initialAccess: null } : null
  })

  function handleAdminLogin(auth) {
    writeStorage(localStorage, ADMIN_TOKEN_STORAGE_KEY, auth.accessToken)
    writeStorage(sessionStorage, ADMIN_TOKEN_STORAGE_KEY, '')
    setAdminSession({ token: auth.accessToken, initialAccess: auth.admin || null })
  }

  function handleAdminSignOut() {
    writeStorage(localStorage, ADMIN_TOKEN_STORAGE_KEY, '')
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
    const hasCallback = Boolean(parseGoogleCallback(window.location.hash))
    const savedToken = !hasCallback
      ? (readStorage(localStorage, TOKEN_STORAGE_KEY) || readStorage(sessionStorage, TOKEN_STORAGE_KEY))
      : ''
    return savedToken
      ? { status: 'loading', token: savedToken, profile: null, attempt: 0 }
      : { status: 'none' }
  })

  useEffect(() => {
    if (restored.status !== 'loading' || !restored.token) return
    let active = true
    let retryTimer = null
    loadProfile(restored.token)
      .then(profile => {
        writeStorage(localStorage, TOKEN_STORAGE_KEY, restored.token)
        writeStorage(sessionStorage, TOKEN_STORAGE_KEY, '')
        if (active) setRestored({ status: 'ready', token: restored.token, profile })
      })
      .catch((err) => {
        if (!active) return
        if (err?.status === 401 || err?.status === 403) {
          writeStorage(localStorage, TOKEN_STORAGE_KEY, '')
          writeStorage(sessionStorage, TOKEN_STORAGE_KEY, '')
          setRestored({ status: 'none' })
          return
        }
        if ((restored.attempt || 0) < 1) {
          retryTimer = setTimeout(() => {
            if (active) {
              setRestored({
                status: 'loading',
                token: restored.token,
                profile: null,
                attempt: (restored.attempt || 0) + 1,
              })
            }
          }, 1500)
          return
        }
        setRestored({
          status: 'error',
          token: restored.token,
          message: err?.message || CONNECTION_WAIT_MESSAGE,
        })
      })
    return () => {
      active = false
      if (retryTimer) clearTimeout(retryTimer)
    }
  }, [restored.status, restored.token, restored.attempt])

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
    const waking = (restored.attempt || 0) > 0
    return <AuthLayout mode="login">
      <WorkspaceLoader
        title={waking ? 'Still getting things ready…' : 'Loading your workspace…'}
        detail={
          waking
            ? 'This is taking a little longer than usual — please wait a moment or refresh the page.'
            : 'Verifying your saved session and loading your campus profile.'
        }
      />
    </AuthLayout>
  }

  if (restored.status === 'error') {
    return <AuthLayout mode="login">
      <div className="screen flow" aria-live="polite">
        <h2>Taking a moment to load</h2>
        <p>{restored.message}</p>
        <button
          className="action primary"
          onClick={() =>
            setRestored({ status: 'loading', token: restored.token, profile: null, attempt: 1 })
          }
        >
          Try again
        </button>
        <button className="text-action" onClick={leave}>Sign out</button>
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
