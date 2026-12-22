import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  base: process.env.VITE_BASE_PATH || '/',
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api/iam': {
        target: 'http://localhost:8081',
        changeOrigin: true,
      },
      '/api/ec2': {
        target: 'http://localhost:8082',
        changeOrigin: true,
      },
      '/api/cloudtrail': {
        target: 'http://localhost:8083',
        changeOrigin: true,
      },
      '/api/v1/cloudwatch': {
        target: 'http://localhost:8084',
        changeOrigin: true,
      },
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
});
