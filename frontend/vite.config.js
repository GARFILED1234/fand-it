import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { campusContours } from './tools/contours.mjs'

export default defineConfig({
  plugins: [vue(), campusContours()],
  server: {
    host: '127.0.0.1',
    port: 5173,
    strictPort: true,
    proxy: { '/api': process.env.API_TARGET || 'http://127.0.0.1:8080' },
  },
})
