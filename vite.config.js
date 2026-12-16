import { defineConfig } from 'vite';
import { VitePWA } from 'vite-plugin-pwa';

const base = process.env.VITE_BASE_PATH || (process.env.NETLIFY ? '/' : '/web-eltitan/');

export default defineConfig({
  base,
  plugins: [
    VitePWA({
      registerType: 'autoUpdate',
      injectRegister: 'auto',
      manifest: {
        name: 'El Titán — Cotillón & Decoración',
        short_name: 'El Titán',
        description: 'Catálogo de cotillón, decoración y artículos para fiestas',
        theme_color: '#0c152b',
        background_color: '#f6f8fc',
        display: 'standalone',
        start_url: base,
        icons: [
          { src: 'android-chrome-192x192.png', sizes: '192x192', type: 'image/png' },
          { src: 'android-chrome-512x512.png', sizes: '512x512', type: 'image/png' }
        ]
      }
    })
  ],
  build: {
    rollupOptions: {
      input: {
        main: 'index.html',
        admin: 'admin.html'
      }
    }
  }
});
