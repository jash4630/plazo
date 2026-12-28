// Único punto de contacto con el servidor. Las pantallas nunca llaman a Supabase directamente.
import { tr } from './i18n'
import { supabase } from './supabase'
import type { Attachment, Comment, Notice, Permission, Profile, Role, Task, TaskDraft } from './types'

const BUCKET = 'adjuntos'
export const MAX_FILE = 10 * 1024 * 1024

async function run<T>(query: PromiseLike<{ data: T | null; error: { message: string } | null }>): Promise<T> {
  const { data, error } = await query
  if (error) throw new Error(translate(error.message))
  return data as T
}
function translate(m: string) {
  if (/failed to fetch|network/i.test(m)) return tr('No hay conexión con el servidor. Comprueba internet y vuelve a intentarlo.')
  if (/row-level security|permission denied/i.test(m)) return tr('No tienes permiso para hacer este cambio.')
  if (/invalid login/i.test(m)) return tr('El correo o la contraseña no son correctos.')
  if (/already registered/i.test(m)) return tr('Ya existe una cuenta con ese correo.')
  return tr(m) // los mensajes de la base de datos también están traducidos
}

export const auth = {
  signIn: (email: string, password: string) => run<unknown>(supabase.auth.signInWithPassword({ email, password })),
  signUp: (email: string, password: string, full_name: string) =>
    run<unknown>(supabase.auth.signUp({ email, password, options: { data: { full_name } } })),
  signOut: () => supabase.auth.signOut({ scope: 'local' }),
  changePassword: (password: string) => run<unknown>(supabase.auth.updateUser({ password })),
}

export interface Snapshot { tasks: Task[]; profiles: Profile[]; permissions: Permission[]; notices: Notice[] }
export async function loadAll(): Promise<Snapshot> {
  const [open, done, profiles, permissions, notices] = await Promise.all([
    run<Task[]>(supabase.from('tasks').select('*').eq('status', 'open').order('due_date', { ascending: true, nullsFirst: false }).limit(1000)),
    run<Task[]>(supabase.from('tasks').select('*').eq('status', 'done').order('completed_at', { ascending: false }).limit(1000)),
    run<Profile[]>(supabase.from('profiles').select('*').order('full_name')),
    run<Permission[]>(supabase.from('assign_permissions').select('*')),
    run<Notice[]>(supabase.from('notifications').select('*').order('created_at', { ascending: false }).limit(50)),
  ])
  return { tasks: [...open, ...done], profiles, permissions, notices }
}

export const tasks = {
  create: (d: TaskDraft, me: string) => run(supabase.from('tasks').insert({ ...d, created_by: me })),
  update: (id: string, changes: Partial<Task>) => run(supabase.from('tasks').update(changes).eq('id', id)),
  async remove(id: string) {
    const files = await run<Attachment[]>(supabase.from('attachments').select('*').eq('task_id', id))
    if (files.length) await run(supabase.storage.from(BUCKET).remove(files.map(f => f.path)))
    await run(supabase.from('tasks').delete().eq('id', id))
  },
}

export const comments = {
  list: (taskId: string) => run<Comment[]>(supabase.from('comments').select('*').eq('task_id', taskId).order('created_at')),
  add: (task_id: string, body: string) => run(supabase.from('comments').insert({ task_id, body })),
  remove: (id: string) => run(supabase.from('comments').delete().eq('id', id)),
}

export const files = {
  list: (taskId: string) => run<Attachment[]>(supabase.from('attachments').select('*').eq('task_id', taskId).order('created_at')),
  async upload(taskId: string, file: File) {
    if (file.size > MAX_FILE) throw new Error(tr('El archivo supera el máximo de 10 MB.'))
    const ext = file.name.match(/\.[A-Za-z0-9]{1,10}$/)?.[0] ?? ''
    const path = `${taskId}/${crypto.randomUUID()}${ext}`
    const mime = file.type || 'application/octet-stream'
    await run(supabase.storage.from(BUCKET).upload(path, file, { contentType: mime }))
    await run(supabase.from('attachments').insert({ task_id: taskId, name: file.name.slice(0, 255), path, size: file.size, mime }))
  },
  /** Enlace de descarga que caduca a los 5 minutos. */
  link: async (a: Attachment) =>
    (await run(supabase.storage.from(BUCKET).createSignedUrl(a.path, 300, { download: a.name }))).signedUrl,
  async remove(a: Attachment) {
    await run(supabase.storage.from(BUCKET).remove([a.path]))
    await run(supabase.from('attachments').delete().eq('id', a.id))
  },
}

export const people = {
  update: (id: string, changes: { role?: Role; active?: boolean; full_name?: string }) =>
    run(supabase.from('profiles').update(changes).eq('id', id)),
  allow: (owner_id: string, grantee_id: string) => run(supabase.from('assign_permissions').insert({ owner_id, grantee_id })),
  revoke: (owner_id: string, grantee_id: string) =>
    run(supabase.from('assign_permissions').delete().eq('owner_id', owner_id).eq('grantee_id', grantee_id)),
}

export const markRead = () =>
  run(supabase.from('notifications').update({ read_at: new Date().toISOString() }).is('read_at', null))

/** Llama a onChange cuando cambia cualquier dato visible para el usuario. */
export function subscribe(onChange: () => void) {
  const channel = supabase.channel(`plazo-${crypto.randomUUID()}`).on('postgres_changes', { event: '*', schema: 'public' }, onChange).subscribe()
  return () => { supabase.removeChannel(channel) }
}
