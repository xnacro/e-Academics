export function SignupProgress({ step }) {
  return <ol className="progress" style={{ '--step': step }} aria-label="Account creation progress">
    {['Account', 'Profile', 'Ready'].map((name, i) => <li key={name} data-active={i <= step} aria-current={i === step ? 'step' : undefined}><span>{i < step ? '\u2713' : i + 1}</span>{name}</li>)}
  </ol>
}


