import { tr, locale } from '../lib/i18n'
import { useState } from 'react'
import { formatDate, iso, isOverdue, today } from '../lib/dates'
import { useStore } from '../store'
import { Icon } from './Icon'

export function Calendar({ onOpen, onNew }: { onOpen: (id: string) => void; onNew?: (date: string) => void }) {
  const { tasks, me } = useStore()
  const [month, setMonth] = useState(() => { const n = new Date(); return new Date(n.getFullYear(), n.getMonth(), 1) })
  const move = (n: number) => setMonth(new Date(month.getFullYear(), month.getMonth() + n, 1))
  const offset = (month.getDay() + 6) % 7 // la semana empieza en lunes
  const length = new Date(month.getFullYear(), month.getMonth() + 1, 0).getDate()
  const days = Array.from({ length: Math.ceil((offset + length) / 7) * 7 },
    (_, i) => new Date(month.getFullYear(), month.getMonth(), i - offset + 1))
  const mine = tasks.filter(t => t.owner_id === me.id && t.request_status === 'accepted' && t.due_date)

  return <div className="calendar">
    <div className="cal-head">
      <h2>{month.toLocaleDateString(locale, { month: 'long', year: 'numeric' })}</h2>
      <button className="icon-btn" aria-label={tr('Mes anterior')} onClick={() => move(-1)}><Icon name="left" /></button>
      <button className="btn" onClick={() => { const n = new Date(); setMonth(new Date(n.getFullYear(), n.getMonth(), 1)) }}>{tr('Hoy')}</button>
      <button className="icon-btn" aria-label={tr('Mes siguiente')} onClick={() => move(1)}><Icon name="right" /></button>
    </div>
    <div className="cal-grid cal-names" aria-hidden="true">{days.slice(0, 7).map(d => <span key={d.getDay()}>{d.toLocaleDateString(locale, { weekday: 'short' })}</span>)}</div>
    <div className="cal-grid">{days.map(d => {
      const key = iso(d), list = mine.filter(t => t.due_date === key)
      return <div key={key} className={'day' + (d.getMonth() !== month.getMonth() ? ' out' : '') + (key === today() ? ' today' : '')}>
        {onNew ? <button className="num" aria-label={tr('Nueva tarea el {0}', formatDate(key))} onClick={() => onNew(key)}>{d.getDate()}</button>
          : <span className="num">{d.getDate()}</span>}
        {list.map(t => <button key={t.id} title={t.title} onClick={() => onOpen(t.id)}
          className={'chip p' + t.priority + (t.status === 'done' ? ' done' : isOverdue(t) ? ' late' : '')}>{t.title}</button>)}
      </div>
    })}</div>
  </div>
}
