import { tr } from './lib/i18n'
import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import * as api from './lib/api'
import type { Profile } from './lib/types'

interface Store extends api.Snapshot {
  me: Profile
  /** Aumenta con cada sincronización; sirve para refrescar comentarios y adjuntos. */
  version: number
  person: (id: string | null) => Profile | undefined
  /** Ejecuta un cambio, sincroniza y muestra el error si falla. Devuelve true si salió bien. */
  act: (work: () => Promise<unknown>, done?: string) => Promise<boolean>
}
const Context = createContext<Store | null>(null)
export const useStore = () => useContext(Context)!

export function StoreProvider({ userId, children }: { userId: string; children: ReactNode }) {
  const [data, setData] = useState<api.Snapshot | null>(null)
  const [version, setVersion] = useState(0)
  const [toast, setToast] = useState<{ text: string; bad: boolean } | null>(null)
  const timer = useRef<number | undefined>(undefined)

  const load = useCallback(async () => {
    try { setData(await api.loadAll()); setVersion(v => v + 1) }
    catch (e) { setToast({ text: (e as Error).message, bad: true }) }
  }, [])

  useEffect(() => {
    load()
    const soon = () => { clearTimeout(timer.current); timer.current = window.setTimeout(load, 300) }
    const visible = () => { if (!document.hidden) soon() }
    const stop = api.subscribe(soon)
    const poll = window.setInterval(visible, 60000) // red de seguridad si cae el tiempo real
    document.addEventListener('visibilitychange', visible)
    window.addEventListener('online', soon)
    return () => {
      stop(); clearInterval(poll); clearTimeout(timer.current)
      document.removeEventListener('visibilitychange', visible); window.removeEventListener('online', soon)
    }
  }, [load])

  useEffect(() => {
    if (!toast) return
    const t = window.setTimeout(() => setToast(null), toast.bad ? 7000 : 3000)
    return () => clearTimeout(t)
  }, [toast])

  const act = useCallback<Store['act']>(async (work, done) => {
    try {
      await work()
      if (done) setToast({ text: done, bad: false })
      await load()
      return true
    } catch (e) { setToast({ text: (e as Error).message, bad: true }); return false }
  }, [load])

  const value = useMemo<Store | null>(() => {
    const me = data?.profiles.find(p => p.id === userId)
    return data && me ? { ...data, me, version, act, person: id => data.profiles.find(p => p.id === id) } : null
  }, [data, userId, version, act])

  return <>
    {value ? <Context.Provider value={value}>{children}</Context.Provider>
      : <div className="center">{toast ? <button className="btn" onClick={load}>{tr('Reintentar')}</button> : <p className="muted">{tr('Sincronizando…')}</p>}</div>}
    {toast && <div className={'toast' + (toast.bad ? ' bad' : '')} role={toast.bad ? 'alert' : 'status'}>{toast.text}</div>}
  </>
}
