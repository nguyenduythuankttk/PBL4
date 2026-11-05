import tailwindcss from '@tailwindcss/vite'
import { readdirSync } from 'node:fs'
import { resolve } from 'node:path'
import { defineConfig } from 'vite'

/*
 * Chia theo loại tệp: html/ (các trang), css/, js/, public/ (file tĩnh giữ nguyên tên).
 * html/ là gốc của trang web nên đường dẫn không có chữ html: html/foods/detail.html -> /foods/detail.html.
 * CSS và JS của trang nằm cùng đường dẫn trong css/, js/: html/foods/detail.html dùng /css/foods/detail.css và /js/foods/detail.js.
 */
const web = import.meta.dirname
const root = resolve(web, 'html')
const pages = Object.fromEntries(
  readdirSync(root, { recursive: true })
    .filter((f) => f.endsWith('.html'))
    .map((f) => [f.slice(0, -5), resolve(root, f)]),
)

export default defineConfig({
  root,
  publicDir: resolve(web, 'public'),
  envDir: web, // .env nằm ở Web/
  // trang viết <script src="/js/..."> và <link href="/css/...">: trỏ về thư mục Web/js/, Web/css/ (nằm ngoài gốc html/)
  resolve: { alias: [{ find: /^\/(js|css)\//, replacement: `${web}/$1/` }] },
  plugins: [tailwindcss()],
  appType: 'mpa',
  build: { outDir: resolve(web, 'dist'), emptyOutDir: true, rollupOptions: { input: pages } },
  server: {
    // Backend chỉ cho phép CORS từ ADMIN_WEB_URL (mặc định http://localhost:8000),
    // nên không để Vite tự nhảy sang cổng khác khi 8000 bận.
    port: 8000,
    strictPort: true,
  },
})
