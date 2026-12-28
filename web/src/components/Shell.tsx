import { tr } from '../lib/i18n'
import { useEffect, useRef, useState } from 'react'
import { auth, markRead } from '../lib/api'
import { formatStamp, noticeText } from '../lib/dates'
import type { Task } from '../lib/types'
import { useStore } from '../store'
import { Brand } from './Login'
import { Calendar } from './Calendar'
import { Icon, type IconName } from './Icon'
import { People } from './People'
import { TaskDetail } from './TaskDetail'
import { TaskEditor } from './TaskEditor'
import { TaskList } from './TaskList'

// Para añadir una sección: una entrada aquí y su componente en <Shell>.
const VIEWS = [
  ['tasks', tr('Mis tareas'), 'tasks'], ['calendar', tr('Calendario'), 'calendar'], ['requests', tr('Solicitudes'), 'inbox'],
  ['sent', tr('Asignadas por mí'), 'sent'], ['history', tr('Historial'), 'history'], ['people', tr('Configuración'), 'settings'],
] as const satisfies readonly (readonly [string, string, IconName])[]
export type View = typeof VIEWS[number][0]
const currentView = (): View => VIEWS.find(v => v[0] === location.hash.slice(1))?.[0] ?? 'tasks'

export function Shell() {
  const { me, tasks, notices, profiles } = useStore()
  const [view, setView] = useState<View>(currentView)
  const [openId, setOpenId] = useState<string | null>(null)
  const [editing, setEditing] = useState<{ task?: Task; date?: string } | null>(null)

  useEffect(() => {
    const change = () => { setView(currentView()); setOpenId(null) }
    window.addEventListener('hashchange', change)
    return () => window.removeEventListener('hashchange', change)
  }, [])

  if (!me.active) return <main className="center"><Brand />
    <h1>{tr('Tu cuenta espera aprobación')}</h1>
    <p className="muted">{tr('Un administrador tiene que darte acceso. Esta página se actualizará sola.')}</p>
    <button className="btn" onClick={auth.signOut}>{tr('Cerrar sesión')}</button></main>

  const badges: Partial<Record<View, number>> = {
    requests: tasks.filter(t => t.owner_id === me.id && t.request_status === 'pending').length,
    people: me.role === 'admin' ? profiles.filter(p => !p.active).length : 0,
  }
  const open = tasks.find(t => t.id === openId)
  const canCreate = me.role !== 'guest'

  return <div className={'shell' + (open ? ' with-detail' : '')}>
    <nav className="nav" aria-label={tr('Secciones')}>
      <Brand />
      {VIEWS.map(([id, label, icon]) =>
        <a key={id} aria-label={label} href={'#' + id} aria-current={view === id ? 'page' : undefined}>
          <Icon name={icon} /><span>{label}</span>{!!badges[id] && <em>{badges[id]}</em>}</a>)}
    </nav>
    <main className="main">
      <header className="top">
        <h1>{VIEWS.find(v => v[0] === view)![1]}</h1>
        <Notices unread={notices.filter(n => !n.read_at).length} onOpen={setOpenId} />
        {canCreate && <button className="btn primary" onClick={() => setEditing({})}><Icon name="plus" />{tr('Nueva tarea')}</button>}
      </header>
      {view === 'people' ? <People />
        : view === 'calendar' ? <Calendar onOpen={setOpenId} onNew={canCreate ? date => setEditing({ date }) : undefined} />
        : <TaskList key={view} view={view} openId={openId} onOpen={setOpenId} />}
    </main>
    {open && <TaskDetail key={open.id} task={open} onClose={() => setOpenId(null)} onEdit={() => setEditing({ task: open })} />}
    {editing && <TaskEditor {...editing} onClose={() => setEditing(null)} />}
  </div>
}

function Notices({ unread, onOpen }: { unread: number; onOpen: (id: string) => void }) {
  const { notices, act, tasks } = useStore()
  const [show, setShow] = useState(false)
  const box = useRef<HTMLDivElement>(null)
  useEffect(() => {
    if (!show) return
    const outside = (e: Event) => { if (!box.current?.contains(e.target as Node)) setShow(false) }
    const key = (e: KeyboardEvent) => { if (e.key === 'Escape') setShow(false) }
    document.addEventListener('pointerdown', outside); document.addEventListener('keydown', key)
    return () => { document.removeEventListener('pointerdown', outside); document.removeEventListener('keydown', key) }
  }, [show])
  return <div className="notices" ref={box}>
    <button className="icon-btn" aria-expanded={show} aria-label={tr('Avisos, {0} sin leer', unread)}
      onClick={() => { setShow(!show); if (!show && unread) act(markRead) }}>
      <Icon name="bell" />{unread > 0 && <em>{unread}</em>}</button>
    {show && <div className="popover">
      {notices.length === 0 && <p className="muted">{tr('Aquí verás solicitudes, respuestas y comentarios.')}</p>}
      {notices.map(n => <button key={n.id} disabled={!tasks.some(t => t.id === n.task_id)}
        onClick={() => { onOpen(n.task_id!); setShow(false) }}>{noticeText(n)}<small>{formatStamp(n.created_at)}</small></button>)}
    </div>}
  </div>
}
