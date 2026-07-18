import { defineConfig } from 'vite';
import vue from '@vitejs/plugin-vue';
import { fileURLToPath, URL } from 'node:url';

// Vite config
// - Vue 3 SFC support
// - Dev proxy:
//     /api/*  -> /  -> Spring Boot (rewrite strips /api)
//     /v1/*   -> /v1 -> Spring Boot (no rewrite, full path forwarded)
// - Alias @ -> src/ (Vue standard)
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    port: 5173,
    proxy: {
      // /api/seq -> Spring Boot /seq (rewrite strips /api)
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/api/, '')
      },
      // /v1/api/sessions -> Spring Boot /v1/api/sessions (no rewrite, full path kept)
      // SessionController 后端 class-level 映射就是 /v1/api/sessions
      '/v1': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      // /files/* -> Spring Boot 静态文件(Word 文档预览/下载)
      '/files': {
        target: 'http://localhost:8080',
        changeOrigin: true
      }
    }
  }
});