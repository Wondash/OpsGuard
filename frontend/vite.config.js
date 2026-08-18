import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// Vite 配置：开发环境下把 /api 代理到 gateway(8080)，前端只请求 /api/*
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    // 统一代理到 gateway；SSE(EventSource) 也需要走这里
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
