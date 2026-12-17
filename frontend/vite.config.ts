/// <reference types="vitest/config" />
import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// Configuración de Vite (herramienta de build y servidor de desarrollo).
export default defineConfig({
  plugins: [react()],
  server: {
    // host: true expone el servidor en la red local: puedes abrir la app desde el
    // móvil con la IP de tu PC (p. ej. http://192.168.1.20:5173) para probarla de verdad.
    host: true,
    // Proxy de desarrollo (dev proxy): las peticiones a /api las reenvía Vite al
    // backend Spring Boot. Para el navegador todo viene del mismo origen
    // (localhost:5173), así que NO hace falta configurar CORS en el backend.
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
  test: {
    // Los tests de este proyecto son de funciones puras: no necesitan navegador.
    environment: 'node',
  },
})
