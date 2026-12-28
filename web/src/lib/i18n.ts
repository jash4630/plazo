import { TEXTS } from './texts'

export type Language = 'auto' | 'es' | 'ca' | 'en'
export const LANGUAGES: Language[] = ['auto', 'es', 'ca', 'en']

export function getLanguage(): Language {
  try { const v = localStorage.getItem('jashflow-language') as Language; return LANGUAGES.includes(v) ? v : 'auto' } catch { return 'auto' }
}
/** Guarda el idioma y recarga la página para aplicarlo a todos los textos. */
export function setLanguage(value: Language) {
  try { localStorage.setItem('jashflow-language', value) } catch { /* navegación privada */ }
  location.reload()
}

// "auto" sigue el idioma del navegador: catalán, inglés o, en cualquier otro caso, español.
const chosen = getLanguage() === 'auto' ? navigator.language.slice(0, 2) : getLanguage()
export const language = chosen === 'ca' || chosen === 'en' ? chosen : 'es'
export const locale = { es: 'es-ES', ca: 'ca-ES', en: 'en-GB' }[language]
document.documentElement.lang = language

/** Traduce un texto escrito en español. Si falta la traducción, lo deja en español. */
export function tr(text: string, ...values: (string | number)[]): string {
  const pair = TEXTS[text]
  const translated = (language === 'ca' ? pair?.[0] : language === 'en' ? pair?.[1] : undefined) ?? text
  return translated.replace(/\{(\d)\}/g, (all, i) => String(values[+i] ?? all))
}
export const languageName = (l: Language) => ({ auto: tr('Como el sistema'), es: 'Español', ca: 'Català', en: 'English' })[l]
