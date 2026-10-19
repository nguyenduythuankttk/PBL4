import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    // Backend chỉ cho phép CORS từ ADMIN_WEB_URL (mặc định http://localhost:8000),
    // nên không để Vite tự nhảy sang cổng khác khi 8000 bận.
    port: 8000,
    strictPort: true,
  },
})
