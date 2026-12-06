import { useState } from 'react'
import { Icon } from '../../../components/Icon'

export const AVATAR_TONES = [
  { id: 0, name: 'Ocean', bg: 'linear-gradient(140deg, #cfe8ff, #d9ddff)', color: '#084ea8' },
  { id: 1, name: 'Indigo', bg: 'linear-gradient(140deg, #dcd8ff, #f1dcff)', color: '#4736b5' },
  { id: 2, name: 'Teal', bg: 'linear-gradient(140deg, #c9f2eb, #d6ecff)', color: '#0c6b63' },
  { id: 3, name: 'Amber', bg: 'linear-gradient(140deg, #ffe9c7, #ffd8d8)', color: '#9c4c10' },
  { id: 4, name: 'Plum', bg: 'linear-gradient(140deg, #f7d9f2, #dde3ff)', color: '#7e2a74' },
]

export function AvatarPreview({ avatarUrl, displayName, tone = 0, size = 'md' }) {
  const [failedUrl, setFailedUrl] = useState(null)
  const palette = AVATAR_TONES[tone] || AVATAR_TONES[0]
  const initial = (displayName || '').trim().slice(0, 1).toUpperCase()
  const showImage = Boolean(avatarUrl && failedUrl !== avatarUrl)

  return <span
    className={`avatar-circle avatar-${size}`}
    style={showImage ? undefined : { background: palette.bg, color: palette.color }}
    aria-hidden="true"
  >
    {showImage
      ? <img src={avatarUrl} alt="" referrerPolicy="no-referrer" onError={() => setFailedUrl(avatarUrl)}/>
      : (initial || <Icon name="cap"/>)}
  </span>
}
