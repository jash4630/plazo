import { locale, tr } from './i18n'
import type { Notice, Task } from './types'

const pad = (n: number) => String(n).padStart(2, '0')
/** Fecha local en formato AAAA-MM-DD (sin saltos por zona horaria). */
export const iso = (d: Date) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
export const parse = (s: string) => { const [y, m, d] = s.split('-').map(Number); return new Date(y, m - 1, d) }
export const today = () => iso(new Date())
export const daysLeft = (due: string) => Math.round((parse(due).getTime() - parse(today()).getTime()) / 86400000)
export const isOverdue = (t: Task) => !!t.due_date && (daysLeft(t.due_date) < 0 ||
  (daysLeft(t.due_date) === 0 && !!t.due_time && t.due_time.slice(0, 5) < new Date().toTimeString().slice(0, 5)))

export const formatDate = (s: string) => parse(s).toLocaleDateString(locale, {
  weekday: 'short', day: 'numeric', month: 'short',
  ...(parse(s).getFullYear() !== new Date().getFullYear() && { year: 'numeric' }) })
export const formatDue = (t: Task) => t.due_date
  ? formatDate(t.due_date) + (t.due_time ? `, ${t.due_time.slice(0, 5)}` : '') : tr('Sin fecha límite')
export const formatStamp = (s: string) => new Date(s).toLocaleString(locale, { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' })

export function recurrenceLabel(t: Pick<Task, 'recurrence' | 'recurrence_interval'>) {
  if (t.recurrence === 'none') return ''
  const [one, many] = {
    daily: ['Cada día', 'Cada {0} días'], weekly: ['Cada semana', 'Cada {0} semanas'],
    monthly: ['Cada mes', 'Cada {0} meses'], yearly: ['Cada año', 'Cada {0} años'],
  }[t.recurrence]
  return tr(t.recurrence_interval === 1 ? one : many, t.recurrence_interval)
}

/** Texto de un aviso en el idioma actual. Los anteriores a 003_idiomas.sql solo existen en español. */
export function noticeText({ type, data, message }: Notice) {
  const text = data && {
    task_request: '{0} te propone: {1}', task_rejected: '{0} ha rechazado: {1}', task_done: '{0} ha completado: {1}',
    task_accepted: data.changed ? '{0} ha aceptado con cambios: {1}' : '{0} ha aceptado: {1}',
    task_modified: '{0} ha modificado: {1}', comment: '{0} ha comentado en: {1}',
    user_pending: '{0} quiere acceder. Apruébalo en Configuración.',
  }[type]
  if (!text) return message
  const base = tr(text, data.actor, data.title ?? '')
  return data.due ? tr('{0} (vence el {1})', base, formatDate(data.due)) : data.note ? `${base} (${data.note})` : base
}
