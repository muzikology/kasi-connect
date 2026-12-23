import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5174,
    // In production, serve the built files and /api from the same origin.
    proxy: { '/api': process.env.API_URL ?? 'http://localhost:8081' },
  },
});
