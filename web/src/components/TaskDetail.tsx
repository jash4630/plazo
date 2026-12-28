import { useEffect, useState, type FormEvent } from 'react'
import * as api from '../lib/api'
import { formatDate, formatDue, formatStamp, recurrenceLabel } from '../lib/dates'
import { PRIORITY, personName, type Attachment, type Comment, type Task } from '../lib/types'
import { useStore } from '../store'
import { Icon } from './Icon'

const size = (n: number) => n < 1048576 ? `${Math.max(1, Math.round(n / 1024))} KB` : `${(n / 1048576).toFixed(1).replace('.', ',')} MB`

export function TaskDetail({ task: t, onClose, onEdit }: { task: Task; onClose: () => void; onEdit: () => void }) {
  const { me, person, act, version } = useStore()
  const [comments, setComments] = useState<Comment[]>([])
  const [files, setFiles] = useState<Attachment[]>([])
  const [confirm, setConfirm] = useState<'delete' | 'reject' | null>(null)
  const [uploading, setUploading] = useState(false)

  useEffect(() => {
    let alive = true
    Promise.all([api.comments.list(t.id), api.files.list(t.id)])
      .then(([c, f]) => { if (alive) { setComments(c); setFiles(f) } }).catch(() => { /* el aviso lo da la sincronización */ })
    return () => { alive = false }
  }, [t.id, version])

  const mine = t.owner_id === me.id
  const pendingForMe = mine && t.request_status === 'pending'
  const canEdit = (mine && t.request_status === 'accepted') || (!mine && t.request_status === 'pending')
  const canDelete = mine || t.request_status !== 'accepted'
  const update = (changes: Partial<Task>, done: string) => act(() => api.tasks.update(t.id, changes), done)

  async function comment(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const form = e.currentTarget, body = String(new FormData(form).get('body')).trim()
    if (body && await act(() => api.comments.add(t.id, body))) form.reset()
  }
  async function upload(list: FileList | null) {
    if (!list?.length) return
    setUploading(true)
    await act(async () => { for (const f of list) await api.files.upload(t.id, f) }, 'Archivo adjuntado')
    setUploading(false)
  }
  const download = (a: Attachment) => act(async () => { location.assign(await api.files.link(a)) })

  return <aside className="detail" aria-label="Detalle de la tarea">
    <header><button className="icon-btn" aria-label="Cerrar detalle" onClick={onClose}><Icon name="close" /></button></header>
    <h2>{t.title}</h2>
    {pendingForMe && <div className="request">
      <p><strong>{personName(person(t.created_by))}</strong> te propone esta tarea.</p>
      {confirm === 'reject'
        ? <form onSubmit={e => { e.preventDefault(); update({ request_status: 'rejected', response_note: String(new FormData(e.currentTarget).get('note')).trim() }, 'Solicitud rechazada').then(ok => ok && onClose()) }}>
            <label>Motivo (opcional)<input name="note" maxLength={1000} autoFocus /></label>
            <div className="actions"><button className="btn danger">Rechazar solicitud</button>
              <button type="button" className="btn" onClick={() => setConfirm(null)}>Volver</button></div></form>
        : <div className="actions">
            <button className="btn primary" onClick={() => update({ request_status: 'accepted' }, 'Solicitud aceptada')}>Aceptar</button>
            <button className="btn" onClick={onEdit}>Modificar</button>
            <button className="btn" onClick={() => setConfirm('reject')}>Rechazar</button></div>}
    </div>}
    {t.request_status === 'rejected' && <p className="request">Solicitud rechazada{t.response_note && `: ${t.response_note}`}</p>}
    {!mine && t.request_status === 'pending' && <p className="request">Esperando la respuesta de {personName(person(t.owner_id))}.</p>}

    <dl>
      <dt>Vence</dt><dd>{formatDue(t)}</dd>
      <dt>Prioridad</dt><dd>{PRIORITY[t.priority]}</dd>
      {t.category && <><dt>Categoría</dt><dd>{t.category}</dd></>}
      {t.recurrence !== 'none' && <><dt>Repetición</dt><dd>{recurrenceLabel(t)}{t.recurrence_until && ` hasta el ${formatDate(t.recurrence_until)}`}</dd></>}
      {t.created_by !== t.owner_id && <><dt>Asignada por</dt><dd>{personName(person(t.created_by))}</dd><dt>Responsable</dt><dd>{personName(person(t.owner_id))}</dd></>}
      {t.completed_at && <><dt>Completada</dt><dd>{formatStamp(t.completed_at)}</dd></>}
    </dl>
    {t.description && <p className="description">{t.description}</p>}

    <div className="actions">
      {mine && t.request_status === 'accepted' && <button className="btn" onClick={() =>
        update({ status: t.status === 'done' ? 'open' : 'done' }, t.status === 'done' ? 'Tarea reabierta' : 'Tarea completada')}>
        {t.status === 'done' ? 'Reabrir' : 'Completar'}</button>}
      {canEdit && t.status === 'open' && <button className="btn" onClick={onEdit}>Modificar</button>}
      {canDelete && !pendingForMe && (confirm === 'delete'
        ? <><button className="btn danger" onClick={() => act(() => api.tasks.remove(t.id), 'Tarea eliminada').then(ok => ok && onClose())}>Eliminar definitivamente</button>
            <button className="btn" onClick={() => setConfirm(null)}>Conservar</button></>
        : <button className="btn" onClick={() => setConfirm('delete')}>Eliminar</button>)}
    </div>

    <h3>Archivos</h3>
    <ul className="files">{files.map(a => <li key={a.id}>
      <button className="link" onClick={() => download(a)}>{a.name}</button><small>{size(a.size)}</small>
      {(a.uploader_id === me.id || mine) && <button className="icon-btn" aria-label={`Quitar ${a.name}`}
        onClick={() => act(() => api.files.remove(a), 'Archivo quitado')}><Icon name="trash" /></button>}</li>)}</ul>
    <label className="btn file"><Icon name="clip" />{uploading ? 'Subiendo…' : 'Adjuntar archivo'}
      <input type="file" multiple disabled={uploading} onChange={e => { upload(e.target.files).finally(() => { e.target.value = '' }) }} /></label>

    <h3>Comentarios</h3>
    <ul className="comments">{comments.map(c => <li key={c.id}>
      <small><strong>{personName(person(c.author_id))}</strong> {formatStamp(c.created_at)}
        {c.author_id === me.id && <button className="link" onClick={() => act(() => api.comments.remove(c.id))}>Borrar</button>}</small>
      <p>{c.body}</p></li>)}</ul>
    <form className="comment" onSubmit={comment}><textarea name="body" rows={2} maxLength={4000} aria-label="Comentario" placeholder="Escribe un comentario" required />
      <button className="btn">Comentar</button></form>
  </aside>
}
