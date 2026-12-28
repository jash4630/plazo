export type Role = 'admin' | 'member' | 'guest'
export type Recurrence = 'none' | 'daily' | 'weekly' | 'monthly' | 'yearly'

export interface Profile { id: string; email: string; full_name: string; role: Role; active: boolean }
export interface Permission { owner_id: string; grantee_id: string }
export interface Task {
  id: string; owner_id: string; created_by: string | null
  title: string; description: string; category: string; priority: number
  due_date: string | null; due_time: string | null
  status: 'open' | 'done'; request_status: 'pending' | 'accepted' | 'rejected'; response_note: string
  recurrence: Recurrence; recurrence_interval: number; recurrence_until: string | null
  completed_at: string | null; created_at: string
}
export interface Comment { id: string; task_id: string; author_id: string | null; body: string; created_at: string }
export interface Attachment { id: string; task_id: string; uploader_id: string | null; name: string; path: string; size: number }
export interface Notice { id: string; type: string; task_id: string | null; message: string; read_at: string | null; created_at: string }

/** Campos que el usuario rellena en el formulario. */
export type TaskDraft = Pick<Task, 'owner_id' | 'title' | 'description' | 'category' | 'priority' | 'due_date'
  | 'due_time' | 'recurrence' | 'recurrence_interval' | 'recurrence_until'>

export const PRIORITY: Record<number, string> = { 1: 'Baja', 2: 'Normal', 3: 'Alta', 4: 'Urgente' }
export const ROLE: Record<Role, string> = { admin: 'Administrador', member: 'Miembro', guest: 'Colaborador limitado' }
export const RECURRENCE: Record<Recurrence, string> = {
  none: 'No se repite', daily: 'Días', weekly: 'Semanas', monthly: 'Meses', yearly: 'Años' }
export const personName = (p?: Profile) => p ? p.full_name || p.email : 'Usuario eliminado'
