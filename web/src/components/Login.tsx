import { tr, LANGUAGES, getLanguage, languageName, setLanguage, type Language } from '../lib/i18n'
import { useState, type FormEvent } from 'react'
import { auth } from '../lib/api'
import { PasswordInput } from './PasswordInput'

export function Login() {
  const [create, setCreate] = useState(false)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const f = new FormData(e.currentTarget)
    const email = String(f.get('email')).trim(), password = String(f.get('password'))
    setBusy(true); setError('')
    try {
      if (create) await auth.signUp(email, password, String(f.get('name')).trim())
      else await auth.signIn(email, password)
    } catch (err) { setError((err as Error).message) } finally { setBusy(false) }
  }

  return <main className="login">
    <section className="hero">
      <img src="./logo.svg" alt="" width="104" height="104" />
      <p className="hero-name">Jash<span>Flow</span></p>
      <p>{tr('Organiza. Prioriza. Avanza.')}</p>
      <small>{tr('Personal Task Manager')}</small>
    </section>
    <form onSubmit={submit}>
      <h1>{create ? tr('Crea tu cuenta') : tr('Entra en tus tareas')}</h1>
      {create && <label>{tr('Nombre')}<input name="name" required maxLength={80} autoComplete="name" /></label>}
      <label>{tr('Correo electrónico')}<input name="email" type="email" required autoComplete="email" /></label>
      <label>{tr('Contraseña')}<PasswordInput minLength={create ? 10 : 1} autoComplete={create ? 'new-password' : 'current-password'} />
        {create && <small>{tr('Mínimo 10 caracteres.')}</small>}</label>
      {error && <p className="error" role="alert">{error}</p>}
      <button className="btn primary" disabled={busy}>{busy ? tr('Un momento…') : create ? tr('Crear cuenta') : tr('Entrar')}</button>
      <button type="button" className="link" onClick={() => { setCreate(!create); setError('') }}>
        {create ? tr('Ya tengo cuenta') : tr('Crear una cuenta nueva')}</button>
      <label>{tr('Idioma')}<select value={getLanguage()} onChange={e => setLanguage(e.target.value as Language)}>
        {LANGUAGES.map(l => <option key={l} value={l}>{languageName(l)}</option>)}</select></label>
    </form>
  </main>
}

export const Brand = () => <span className="brand"><img src="./logo.svg" alt="" width="32" height="32" /><b>Jash<i>Flow</i></b></span>
