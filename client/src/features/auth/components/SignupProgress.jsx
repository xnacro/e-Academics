export function SignupProgress({ step }) {
  return <ol className="progress" aria-label="Account creation progress">
    {['Account', 'Verify', 'Ready'].map((name, i) => <li key={name} data-active={i <= step} aria-current={i === step ? 'step' : undefined}><span>{i < step ? '✓' : i + 1}</span>{name}</li>)}
  </ol>
}
