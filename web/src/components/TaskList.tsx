import { tr, locale } from '../lib/i18n'
import { useMemo, useState } from 'react'
import * as api from '../lib/api'
import { daysLeft, formatDate, formatDue, iso, isOverdue, recurrenceLabel } from '../lib/dates'
import { PRIORITY, personName, type Task } from '../lib/types'
import { useStore } from '../store'
import { Icon } from './Icon'
import type { View } from './Shell'

const EMPTY: Partial<Record<View, string>> = {
  tasks: tr('No tienes tareas pendientes. Crea una con «Nueva tarea».'),
  requests: tr('No tienes solicitudes por responder.'),
  sent: tr('No has asignado tareas a nadie. Al crear una tarea puedes elegir a quién se la propones.'),
  history: tr('Las tareas que completes aparecerán aquí.'),
}
const plain = (s: string) => s.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase()

export function TaskList({ view, openId, onOpen }: { view: View; openId: string | null; onOpen: (id: string) => void }) {
  const { tasks, me } = useStore()
  const [text, setText] = useState('')
  const [priority, setPriority] = useState('')
  const [category, setCategory] = useState('')

  const base = useMemo(() => tasks.filter(t =>
    view === 'requests' ? t.owner_id === me.id && t.request_status === 'pending'
    : view === 'sent' ? t.created_by === me.id && t.owner_id !== me.id
    : view === 'history' ? t.owner_id === me.id && t.status === 'done'
    : t.owner_id === me.id && t.request_status === 'accepted' && t.status === 'open'), [tasks, view, me.id])
  const categories = [...new Set(base.map(t => t.category).filter(Boolean))].sort((a, b) => a.localeCompare(b))
  const shown = base.filter(t => (!priority || t.priority === +priority) && (!category || t.category === category)
    && plain(`${t.title} ${t.description} ${t.category}`).includes(plain(text.trim())))

  return <>
    <div className="filters" role="search">
      <label className="search"><Icon name="search" /><input type="search" placeholder={tr('Buscar tareas')} aria-label={tr('Buscar tareas')}
        value={text} onChange={e => setText(e.target.value)} /></label>
      <select aria-label={tr('Prioridad')} value={priority} onChange={e => setPriority(e.target.value)}>
        <option value="">{tr('Cualquier prioridad')}</option>
        {[4, 3, 2, 1].map(p => <option key={p} value={p}>{PRIORITY[p]}</option>)}</select>
      <select aria-label={tr('Categoría')} value={category} onChange={e => setCategory(e.target.value)}>
        <option value="">{tr('Todas las categorías')}</option>
        {categories.map(c => <option key={c}>{c}</option>)}</select>
    </div>
    {shown.length === 0 && <p className="empty">{base.length ? tr('Ninguna tarea coincide con la búsqueda.') : EMPTY[view]}</p>}
    {group(shown, view).map(([label, list]) => <section key={label} className="group">
      <h2>{label}<span>{list.length}</span></h2>
      <ul>{list.map(t => <TaskRow key={t.id} task={t} view={view} selected={t.id === openId} onOpen={() => onOpen(t.id)} />)}</ul>
    </section>)}
  </>
}

function group(list: Task[], view: View): [string, Task[]][] {
  const groups = new Map<string, Task[]>()
  const order = view === 'tasks' ? [tr('Vencidas'), tr('Hoy'), tr('Próximos 7 días'), tr('Más adelante'), tr('Sin fecha')]
    : view === 'sent' ? [tr('Esperando respuesta'), tr('Aceptadas'), tr('Rechazadas'), tr('Completadas')] : []
  order.forEach(o => groups.set(o, []))
  for (const t of list) {
    let key = tr('Por responder')
    if (view === 'history') key = new Date(t.completed_at!).toLocaleDateString(locale, { month: 'long', year: 'numeric' })
    else if (view === 'sent') key = t.status === 'done' ? tr('Completadas') : { pending: tr('Esperando respuesta'), accepted: tr('Aceptadas'), rejected: tr('Rechazadas') }[t.request_status]
    else if (view === 'tasks') {
      const d = t.due_date ? daysLeft(t.due_date) : null
      key = d === null ? tr('Sin fecha') : isOverdue(t) ? tr('Vencidas') : d === 0 ? tr('Hoy') : d <= 7 ? tr('Próximos 7 días') : tr('Más adelante')
    }
    groups.set(key, [...(groups.get(key) ?? []), t])
  }
  if (view === 'tasks') groups.forEach(g => g.sort((a, b) =>
    (a.due_date ?? '').localeCompare(b.due_date ?? '') || b.priority - a.priority || (a.due_time ?? '99').localeCompare(b.due_time ?? '99')))
  return [...groups].filter(([, g]) => g.length)
}

function TaskRow({ task: t, view, selected, onOpen }: { task: Task; view: View; selected: boolean; onOpen: () => void }) {
  const { me, act, person } = useStore()
  const mine = t.owner_id === me.id && t.request_status === 'accepted'
  const other = t.owner_id !== me.id ? tr('Para {0}', personName(person(t.owner_id)))
    : t.created_by !== me.id ? tr('De {0}', personName(person(t.created_by))) : ''
  const toggle = () => act(() => api.tasks.update(t.id, { status: t.status === 'done' ? 'open' : 'done' }),
    t.status === 'done' ? tr('Tarea reabierta') : tr('Tarea completada'))
  return <li className={'row' + (selected ? ' selected' : '') + (t.status === 'done' ? ' done' : '')}>
    <Countdown task={t} />
    {mine && <button className="check" role="checkbox" aria-checked={t.status === 'done'}
      aria-label={tr('Completar {0}', t.title)} onClick={toggle}><Icon name="check" /></button>}
    <button className="row-body" onClick={onOpen}>
      <strong>{t.title}</strong>
      <span className="meta">
        <span>{view === 'history' ? tr('Completada el {0}', formatDate(iso(new Date(t.completed_at!)))) : formatDue(t)}</span>
        {t.priority >= 3 && <span className={'prio p' + t.priority}>{PRIORITY[t.priority]}</span>}
        {t.category && <span>{t.category}</span>}
        {t.recurrence !== 'none' && <span className="with-icon"><Icon name="repeat" />{recurrenceLabel(t)}</span>}
        {other && <span>{other}</span>}
      </span>
    </button>
  </li>
}

/** Cuenta atrás: días restantes y las tres marcas de aviso (7, 3 y 1 día). */
export function Countdown({ task: t }: { task: Task }) {
  if (t.status === 'done' || !t.due_date) return <span className="count none" aria-hidden="true">–</span>
  const d = daysLeft(t.due_date)
  const tone = isOverdue(t) ? 'late' : d <= 1 ? 'hot' : d <= 3 ? 'warm' : d <= 7 ? 'near' : ''
  return <span className={'count ' + tone} title={tr('Marcas de aviso: 7, 3 y 1 día')}>
    <b>{Math.abs(d)}</b><small>{d < 0 ? (d === -1 ? tr('día tarde') : tr('días tarde')) : d === 1 ? tr('día') : tr('días')}</small>
    <i aria-hidden="true">{[7, 3, 1].map(n => <u key={n} className={d <= n ? 'on' : ''} />)}</i>
  </span>
}
