import type { Task } from './types'

const pad = (n: number) => String(n).padStart(2, '0')
/** Fecha local en formato AAAA-MM-DD (sin saltos por zona horaria). */
export const iso = (d: Date) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
export const parse = (s: string) => { const [y, m, d] = s.split('-').map(Number); return new Date(y, m - 1, d) }
export const today = () => iso(new Date())
export const daysLeft = (due: string) => Math.round((parse(due).getTime() - parse(today()).getTime()) / 86400000)
export const isOverdue = (t: Task) => !!t.due_date && (daysLeft(t.due_date) < 0 ||
  (daysLeft(t.due_date) === 0 && !!t.due_time && t.due_time.slice(0, 5) < new Date().toTimeString().slice(0, 5)))

export const formatDate = (s: string) => parse(s).toLocaleDateString('es-ES', {
  weekday: 'short', day: 'numeric', month: 'short',
  ...(parse(s).getFullYear() !== new Date().getFullYear() && { year: 'numeric' }) })
export const formatDue = (t: Task) => t.due_date
  ? formatDate(t.due_date) + (t.due_time ? `, ${t.due_time.slice(0, 5)}` : '') : 'Sin fecha límite'
export const formatStamp = (s: string) => new Date(s).toLocaleString('es-ES', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' })

export function recurrenceLabel(t: Pick<Task, 'recurrence' | 'recurrence_interval'>) {
  const names = { none: ['', ''], daily: ['día', 'días'], weekly: ['semana', 'semanas'], monthly: ['mes', 'meses'], yearly: ['año', 'años'] }
  const [one, many] = names[t.recurrence]
  return t.recurrence === 'none' ? '' : t.recurrence_interval === 1 ? `Cada ${one}` : `Cada ${t.recurrence_interval} ${many}`
}
