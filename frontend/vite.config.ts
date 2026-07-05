import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import path from 'path';

export default defineConfig({
  plugins: [react()],
  resolve: {
    // Must mirror tsconfig.json's "paths" entry exactly. tsc only uses that
    // config for type-checking — it doesn't affect how Vite/Rollup actually
    // resolves modules at build time, which is a separate mechanism. Missing
    // this meant `tsc -b` passed cleanly while `vite build` failed outright,
    // which is exactly the kind of gap a type-check-only CI step would miss.
    alias: { '@': path.resolve(__dirname, './src') },
  },
  server: {
    port: 5173,
    proxy: {
      '/api': { target: 'http://localhost:8080', changeOrigin: true },
      '/ws': { target: 'http://localhost:8080', ws: true, changeOrigin: true },
    },
  },
});
