import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// base './' permite publicar en cualquier subcarpeta (GitHub Pages incluido).
export default defineConfig({ base: './', plugins: [react()] })
