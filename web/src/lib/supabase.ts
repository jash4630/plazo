import { createClient } from '@supabase/supabase-js'
import { SUPABASE_KEY, SUPABASE_URL } from '../config'

export const configured = !SUPABASE_URL.includes('TU-PROYECTO') && !SUPABASE_KEY.includes('PEGA_AQUI')
export const supabase = createClient(SUPABASE_URL, SUPABASE_KEY)
