import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  server: {
    // In development the API runs separately; the proxy keeps both on one origin.
    proxy: { '/api': 'http://localhost:8080' },
  },
});
