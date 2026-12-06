const paths = {
  mail: <><rect x="3" y="5" width="18" height="14" rx="3"/><path d="m4 7 8 6 8-6"/></>,
  lock: <><rect x="5" y="10" width="14" height="11" rx="3"/><path d="M8 10V7a4 4 0 0 1 8 0v3m-4 5v2"/></>,
  eye: <><path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z"/><circle cx="12" cy="12" r="3"/></>,
  chevron: <path d="m6 9 6 6 6-6"/>,
  arrow: <path d="M4 12h15m-5-5 5 5-5 5"/>,
  cap: <><path fill="currentColor" stroke="none" d="M1 8 12 3l11 5-11 5zm4 4 7 3 7-3v4l-7 4-7-4z"/><path d="M22 9v7"/></>,
}
export function Icon({ name }) {
  return <svg className="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{paths[name]}</svg>
}
