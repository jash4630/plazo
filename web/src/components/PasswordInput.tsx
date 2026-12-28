import { tr } from '../lib/i18n'
import { useState } from 'react'
import { Icon } from './Icon'

/** Contraseña con el ojo para mostrarla u ocultarla. Siempre empieza oculta. */
export function PasswordInput({ minLength, autoComplete }: { minLength: number; autoComplete: string }) {
  const [visible, setVisible] = useState(false)
  return <span className="password">
    <input name="password" type={visible ? 'text' : 'password'} required minLength={minLength} autoComplete={autoComplete} />
    <button type="button" className="icon-btn" aria-label={visible ? tr('Ocultar contraseña') : tr('Mostrar contraseña')}
      onClick={() => setVisible(!visible)}><Icon name={visible ? 'eyeOff' : 'eye'} /></button>
  </span>
}
