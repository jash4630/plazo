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
      <p>Organiza. Prioriza. Avanza.</p>
      <small>Personal Task Manager</small>
    </section>
    <form onSubmit={submit}>
      <h1>{create ? 'Crea tu cuenta' : 'Entra en tus tareas'}</h1>
      {create && <label>Nombre<input name="name" required maxLength={80} autoComplete="name" /></label>}
      <label>Correo electrónico<input name="email" type="email" required autoComplete="email" /></label>
      <label>Contraseña<PasswordInput minLength={create ? 10 : 1} autoComplete={create ? 'new-password' : 'current-password'} />
        {create && <small>Mínimo 10 caracteres.</small>}</label>
      {error && <p className="error" role="alert">{error}</p>}
      <button className="btn primary" disabled={busy}>{busy ? 'Un momento…' : create ? 'Crear cuenta' : 'Entrar'}</button>
      <button type="button" className="link" onClick={() => { setCreate(!create); setError('') }}>
        {create ? 'Ya tengo cuenta' : 'Crear una cuenta nueva'}</button>
    </form>
  </main>
}

export const Brand = () => <span className="brand"><img src="./logo.svg" alt="" width="32" height="32" /><b>Jash<i>Flow</i></b></span>
