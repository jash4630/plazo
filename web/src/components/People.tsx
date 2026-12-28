import { tr, LANGUAGES, getLanguage, languageName, setLanguage, type Language } from '../lib/i18n'
import { useState, type FormEvent } from 'react'
import { auth, people } from '../lib/api'
import { applyTheme, getTheme, type Theme } from '../lib/theme'
import { ROLE, personName, type Role } from '../lib/types'
import { useStore } from '../store'
import { PasswordInput } from './PasswordInput'

export function People() {
  const { me, profiles, permissions, act } = useStore()
  const [theme, setTheme] = useState<Theme>(getTheme)
  const others = profiles.filter(p => p.id !== me.id)
  const allowed = (id: string) => permissions.some(p => p.owner_id === me.id && p.grantee_id === id)

  async function changePassword(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const form = e.currentTarget
    if (await act(() => auth.changePassword(String(new FormData(form).get('password'))), tr('Contraseña cambiada'))) form.reset()
  }

  return <div className="people">
    <section><h2>{tr('Quién puede asignarme tareas')}</h2>
      <p className="muted">{tr('Lo que te propongan llegará como solicitud: tú decides si la aceptas.')}</p>
      {others.filter(p => p.active).length === 0 && <p className="empty">{tr('Aún no hay más personas con acceso. Comparte la dirección de esta web para que creen su cuenta.')}</p>}
      <ul>{others.filter(p => p.active).map(p => <li key={p.id}>
        <span>{personName(p)}<small>{p.email}</small></span>
        <label className="switch"><input type="checkbox" checked={allowed(p.id)} aria-label={tr('Permitir que {0} me asigne tareas', personName(p))}
          onChange={() => act(() => allowed(p.id) ? people.revoke(me.id, p.id) : people.allow(me.id, p.id))} /><i /></label></li>)}</ul>
    </section>
    {me.role === 'admin' && <section><h2>{tr('Usuarios y roles')}</h2>
      <p className="muted">{tr('Los miembros crean y asignan tareas. Los colaboradores limitados solo reciben, completan y comentan.')}</p>
      <ul>{[...profiles].sort((a, b) => +a.active - +b.active).map(p => <li key={p.id}>
        <span>{personName(p)}<small>{p.email}{!p.active && ` · ${tr('sin acceso')}`}</small></span>
        <select aria-label={tr('Rol de {0}', personName(p))} value={p.role} onChange={e => act(() => people.update(p.id, { role: e.target.value as Role }), tr('Rol actualizado'))}>
          {Object.entries(ROLE).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select>
        <button className={'btn' + (p.active ? '' : ' primary')} disabled={p.id === me.id}
          onClick={() => act(() => people.update(p.id, { active: !p.active }), p.active ? tr('Acceso retirado') : tr('Acceso concedido'))}>
          {p.active ? tr('Retirar acceso') : tr('Dar acceso')}</button></li>)}</ul>
    </section>}
    <section><h2>{tr('Tu cuenta')}</h2>
      <p className="muted">{personName(me)} · {me.email} · {ROLE[me.role]}</p>
      <div className="account">
        <label>{tr('Aspecto')}<select value={theme} onChange={e => { const t = e.target.value as Theme; setTheme(t); applyTheme(t) }}>
          <option value="auto">{tr('Como el sistema')}</option><option value="light">{tr('Claro')}</option><option value="dark">{tr('Oscuro')}</option></select></label>
        <label>{tr('Idioma')}<select value={getLanguage()} onChange={e => setLanguage(e.target.value as Language)}>
          {LANGUAGES.map(l => <option key={l} value={l}>{languageName(l)}</option>)}</select></label>
        <form onSubmit={changePassword}><label>{tr('Nueva contraseña')}<PasswordInput minLength={10} autoComplete="new-password" /></label>
          <button className="btn">{tr('Cambiar contraseña')}</button></form>
        <button className="btn" onClick={auth.signOut}>{tr('Cerrar sesión')}</button>
      </div>
    </section>
  </div>
}
