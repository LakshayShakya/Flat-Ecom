import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// The frontend talks to Spring Boot through this proxy, so the browser only ever
// sees same-origin requests (no CORS, no mixed content, works behind the preview host).
export default defineConfig({
  plugins: [react()],
  server: {
    host: '0.0.0.0',
    port: 5173,
    allowedHosts: true,
    proxy: {
      '/api': { target: 'http://127.0.0.1:8080', changeOrigin: true },
      '/images': { target: 'http://127.0.0.1:8080', changeOrigin: true },
    },
  },
})
