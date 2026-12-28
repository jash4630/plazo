export type Theme = 'auto' | 'light' | 'dark'
export function getTheme(): Theme {
  try { return (localStorage.getItem('plazo-theme') as Theme) || 'auto' } catch { return 'auto' }
}
export function applyTheme(theme: Theme = getTheme()) {
  try { localStorage.setItem('plazo-theme', theme) } catch { /* navegación privada */ }
  if (theme === 'auto') delete document.documentElement.dataset.theme
  else document.documentElement.dataset.theme = theme
}
