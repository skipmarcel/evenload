import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

// In development the screen runs on 5180 and passes every /api request on to the Java server on 8080.
export default defineConfig({
  plugins: [react()],
  server: { port: 5180, strictPort: true, proxy: { '/api': 'http://localhost:8080' } },
});
