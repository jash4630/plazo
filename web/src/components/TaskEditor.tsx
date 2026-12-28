import { tr } from '../lib/i18n'
import { useEffect, useRef, useState, type FormEvent } from 'react'
import * as api from '../lib/api'
import { PRIORITY, RECURRENCE, personName, type Recurrence, type Task, type TaskDraft } from '../lib/types'
import { useStore } from '../store'
import { Icon } from './Icon'

/** Crea o modifica. En una solicitud recibida, guardar equivale a "aceptar con cambios". */
export function TaskEditor({ task, date, onClose }: { task?: Task; date?: string; onClose: () => void }) {
  const { me, permissions, person, tasks, act } = useStore()
  const dialog = useRef<HTMLDialogElement>(null)
  const [recurrence, setRecurrence] = useState<Recurrence>(task?.recurrence ?? 'none')
  const [busy, setBusy] = useState(false)
  useEffect(() => { dialog.current?.showModal() }, [])

  const targets = permissions.filter(p => p.grantee_id === me.id && person(p.owner_id)?.active).map(p => person(p.owner_id)!)
  const answering = task && task.owner_id === me.id && task.request_status !== 'accepted'
  const categories = [...new Set(tasks.map(t => t.category).filter(Boolean))]

  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const f = new FormData(e.currentTarget)
    const get = (k: string) => String(f.get(k) ?? '').trim()
    const draft: TaskDraft = {
      owner_id: task?.owner_id ?? (get('owner') || me.id), title: get('title'), description: get('description'),
      category: get('category'), priority: +get('priority'), due_date: get('due') || null,
      due_time: get('due') ? get('time') || null : null, recurrence,
      recurrence_interval: +get('interval') || 1, recurrence_until: recurrence !== 'none' ? get('until') || null : null,
    }
    setBusy(true)
    const ok = await act(() => task
      ? api.tasks.update(task.id, { ...draft, ...(answering && { request_status: 'accepted' as const }) })
      : api.tasks.create(draft, me.id),
      answering ? tr('Solicitud aceptada con cambios') : task ? tr('Cambios guardados') : draft.owner_id === me.id ? tr('Tarea creada') : tr('Solicitud enviada'))
    setBusy(false)
    if (ok) onClose()
  }

  return <dialog ref={dialog} className="editor" onClose={onClose} aria-labelledby="editor-title">
    <form onSubmit={submit}>
      <header><h2 id="editor-title">{answering ? tr('Modificar y aceptar') : task ? tr('Modificar tarea') : tr('Nueva tarea')}</h2>
        <button type="button" className="icon-btn" aria-label={tr('Cerrar')} onClick={onClose}><Icon name="close" /></button></header>
      <label>{tr('Título')}<input name="title" required maxLength={200} defaultValue={task?.title} autoFocus /></label>
      <label>{tr('Descripción')}<textarea name="description" rows={3} maxLength={10000} defaultValue={task?.description} /></label>
      {!task && targets.length > 0 && <label>{tr('Para')}<select name="owner">
        <option value={me.id}>{tr('Mí')}</option>{targets.map(p => <option key={p.id} value={p.id}>{personName(p)}</option>)}</select></label>}
      <div className="pair">
        <label>{tr('Fecha límite')}<input name="due" type="date" required={recurrence !== 'none'} defaultValue={task?.due_date ?? date ?? ''} /></label>
        <label>{tr('Hora (opcional)')}<input name="time" type="time" defaultValue={task?.due_time?.slice(0, 5)} /></label>
        <label>{tr('Prioridad')}<select name="priority" defaultValue={task?.priority ?? 2}>
          {[1, 2, 3, 4].map(p => <option key={p} value={p}>{PRIORITY[p]}</option>)}</select></label>
        <label>{tr('Categoría')}<input name="category" list="categories" maxLength={40} defaultValue={task?.category} />
          <datalist id="categories">{categories.map(c => <option key={c} value={c} />)}</datalist></label>
        <label>{tr('Repetición')}<select value={recurrence} onChange={e => setRecurrence(e.target.value as Recurrence)}>
          {Object.entries(RECURRENCE).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select></label>
        {recurrence !== 'none' && <>
          <label>{tr({ daily: 'Cada cuántos días', weekly: 'Cada cuántas semanas', monthly: 'Cada cuántos meses', yearly: 'Cada cuántos años' }[recurrence])}<input name="interval" type="number" min={1} max={365} required defaultValue={task?.recurrence_interval ?? 1} /></label>
          <label>{tr('Repetir hasta (opcional)')}<input name="until" type="date" defaultValue={task?.recurrence_until ?? ''} /></label></>}
      </div>
      <footer><button type="button" className="btn" onClick={onClose}>{tr('Cancelar')}</button>
        <button className="btn primary" disabled={busy}>{answering ? tr('Guardar y aceptar') : task ? tr('Guardar cambios') : tr('Crear tarea')}</button></footer>
    </form>
  </dialog>
}
