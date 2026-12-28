import { StrictMode, useEffect, useState } from 'react'
import { createRoot } from 'react-dom/client'
import type { Session } from '@supabase/supabase-js'
import '@fontsource-variable/figtree'
import './styles.css'
import { applyTheme } from './lib/theme'
import { configured, supabase } from './lib/supabase'
import { StoreProvider } from './store'
import { Login } from './components/Login'
import { Shell } from './components/Shell'

applyTheme()

function App() {
  const [session, setSession] = useState<Session | null | undefined>(undefined)
  useEffect(() => {
    supabase.auth.getSession().then(({ data }) => setSession(data.session))
    const { data } = supabase.auth.onAuthStateChange((_event, s) => setSession(s))
    return () => data.subscription.unsubscribe()
  }, [])
  if (!configured) return <div className="center"><p>Falta configurar Supabase: edita <code>web/src/config.ts</code> (fase 1 de la guía).</p></div>
  if (session === undefined) return null
  return session
    ? <StoreProvider key={session.user.id} userId={session.user.id}><Shell /></StoreProvider>
    : <Login />
}

createRoot(document.getElementById('root')!).render(<StrictMode><App /></StrictMode>)
