import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// The proxy keeps frontend and API on one origin, so SameSite cookies work.
export default defineConfig({
  plugins: [react()],
  server: { port: 5173, proxy: { '/api': 'http://localhost:8080' } },
});
