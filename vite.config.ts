import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import { VitePWA } from 'vite-plugin-pwa';

export default defineConfig({
  plugins: [react(), VitePWA({
    registerType: 'autoUpdate',
    includeAssets: ['favicon.svg'],
    manifest: {
      name: 'Kannada Companion', short_name: 'Kannada Buddy', description: 'Kannada ↔ Hindi voice companion for Bengaluru',
      theme_color: '#f6f7f3', background_color: '#f6f7f3', display: 'standalone', orientation: 'portrait',
      icons: [
        { src: '/icon.svg', sizes: 'any', type: 'image/svg+xml', purpose: 'any maskable' }
      ]
    },
    workbox: { navigateFallback: '/offline.html', globPatterns: ['**/*.{js,css,html,svg,woff2}'], runtimeCaching: [] }
  })],
  server: { proxy: { '/api': 'http://localhost:3001' } }
});
