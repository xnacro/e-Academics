import { useState } from 'react'
import { googleSignInUrl, rememberIntent } from '../services/googleAuth'

export function GoogleButton({ intent = 'login' }) {
  const [connecting, setConnecting] = useState(false)

  return <a
    className={`action google ${connecting ? 'is-busy' : ''}`}
    href={googleSignInUrl}
    aria-disabled={connecting}
    onClick={(e) => {
      if (connecting) {
        e.preventDefault()
        return
      }
      rememberIntent(intent)
      setConnecting(true)
    }}
  >
    {connecting ? (
      <span className="auth-spinner" aria-hidden="true" />
    ) : (
      <svg viewBox="0 0 48 48" aria-hidden="true" width="23" height="23">
        <path fill="#4285f4" d="M44 24.5c0-1.4-.1-2.8-.4-4.1H24v7.8h11.2a9.6 9.6 0 0 1-4.2 6.3l6.5 5C41.6 35.7 44 30.6 44 24.5Z"/>
        <path fill="#34a853" d="M24 45c5.6 0 10.3-1.9 13.5-5.5l-6.5-5c-1.8 1.2-4.1 1.9-7 1.9-5.3 0-9.8-3.6-11.4-8.4l-6.7 5.2A21 21 0 0 0 24 45Z"/>
        <path fill="#fbbc05" d="M12.6 28a12.5 12.5 0 0 1 0-8l-6.7-5.2a21 21 0 0 0 0 18.4Z"/>
        <path fill="#ea4335" d="M24 11.6c3 0 5.7 1 7.8 3l5.9-5.9A20 20 0 0 0 24 3a21 21 0 0 0-18.1 11.8l6.7 5.2A12.1 12.1 0 0 1 24 11.6Z"/>
      </svg>
    )}
    {connecting ? 'Connecting to Google...' : 'Continue with Google'}
  </a>
}
