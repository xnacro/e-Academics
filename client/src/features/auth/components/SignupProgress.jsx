import { Icon } from '../../../components/Icon'

const STEPS = ['Account', 'Personal', 'Profile']

export function SignupProgress({ step }) {
  return <ol className="progress" aria-label="Account creation progress">
    {STEPS.map((name, i) => {
      const state = i < step ? 'done' : i === step ? 'current' : 'upcoming'
      return <li key={name} data-state={state} aria-current={state === 'current' ? 'step' : undefined}>
        <span>{state === 'done' ? <Icon name="check"/> : i + 1}</span>
        {name}
      </li>
    })}
  </ol>
}
