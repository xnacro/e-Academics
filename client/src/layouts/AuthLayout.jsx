import { Icon } from '../components/Icon'
import './AuthLayout.css'

export function AuthLayout({ children }) {
  return <main className="auth-layout">
    <header className="campus"><div className="campus-title">
      <Icon name="cap"/><h1>E-Academics</h1><p>Your campus, your academics.<br/>All in one place.</p>
    </div></header>
    <section className="auth-sheet" aria-label="Account access"><div className="auth-content">{children}</div></section>
  </main>
}
