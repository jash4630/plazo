// Función "push": despierta los móviles mediante Firebase Cloud Messaging.
// La llama la base de datos (002_notificaciones_push.sql), nunca la app ni la web.
// Secretos necesarios: PUSH_SECRET y FIREBASE_SERVICE_ACCOUNT (el JSON completo).

interface ServiceAccount { project_id: string; client_email: string; private_key: string }

let cached: { token: string; expires: number } | null = null

const base64url = (data: string | ArrayBuffer) => {
  const bytes = typeof data === 'string' ? new TextEncoder().encode(data) : new Uint8Array(data)
  return btoa(String.fromCharCode(...bytes)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
}

/** Cambia la cuenta de servicio por un token temporal de Google (dura 1 hora). */
async function googleToken(account: ServiceAccount): Promise<string> {
  const now = Math.floor(Date.now() / 1000)
  if (cached && cached.expires > now + 60) return cached.token
  const claim = `${base64url(JSON.stringify({ alg: 'RS256', typ: 'JWT' }))}.${base64url(JSON.stringify({
    iss: account.client_email, scope: 'https://www.googleapis.com/auth/firebase.messaging',
    aud: 'https://oauth2.googleapis.com/token', iat: now, exp: now + 3600,
  }))}`
  const der = Uint8Array.from(atob(account.private_key.replace(/-----[^-]+-----|\s/g, '')), c => c.charCodeAt(0))
  const key = await crypto.subtle.importKey('pkcs8', der, { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' }, false, ['sign'])
  const signature = await crypto.subtle.sign('RSASSA-PKCS1-v1_5', key, new TextEncoder().encode(claim))
  const response = await fetch('https://oauth2.googleapis.com/token', {
    method: 'POST',
    body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion: `${claim}.${base64url(signature)}` }),
  })
  const data = await response.json()
  if (!response.ok) throw new Error(`Google no acepta la cuenta de servicio: ${data.error_description ?? data.error}`)
  cached = { token: data.access_token, expires: now + data.expires_in }
  return cached.token
}

/** Devuelve true si el móvil ya no existe (app desinstalada o sesión cerrada). */
async function send(account: ServiceAccount, bearer: string, token: string): Promise<boolean> {
  const response = await fetch(`https://fcm.googleapis.com/v1/projects/${account.project_id}/messages:send`, {
    method: 'POST',
    headers: { Authorization: `Bearer ${bearer}`, 'Content-Type': 'application/json' },
    body: JSON.stringify({ message: { token, data: { action: 'sync' }, android: { priority: 'HIGH', ttl: '86400s' } } }),
  })
  if (response.ok) return false
  const text = await response.text()
  console.error('FCM', response.status, text)
  return text.includes('UNREGISTERED')
}

async function forget(token: string) {
  let key = Deno.env.get('SUPABASE_SERVICE_ROLE_KEY')
  if (!key) key = Object.values(JSON.parse(Deno.env.get('SUPABASE_SECRET_KEYS') ?? '{}'))[0] as string | undefined
  if (!key) return
  const headers: Record<string, string> = { apikey: key }
  if (key.startsWith('eyJ')) headers.Authorization = `Bearer ${key}`
  await fetch(`${Deno.env.get('SUPABASE_URL')}/rest/v1/device_tokens?token=eq.${encodeURIComponent(token)}`, { method: 'DELETE', headers })
}

Deno.serve(async (request: Request) => {
  const secret = Deno.env.get('PUSH_SECRET')
  if (!secret || request.headers.get('x-push-secret') !== secret) return new Response('No autorizado', { status: 401 })
  try {
    const { tokens } = await request.json() as { tokens: string[] }
    const account = JSON.parse(Deno.env.get('FIREBASE_SERVICE_ACCOUNT') ?? '') as ServiceAccount
    const bearer = await googleToken(account)
    let sent = 0
    await Promise.all(tokens.map(async token => {
      if (await send(account, bearer, token)) await forget(token)
      else sent++
    }))
    return Response.json({ procesados: tokens.length, vigentes: sent })
  } catch (error) {
    console.error(error)
    return Response.json({ error: String(error) }, { status: 500 })
  }
})
