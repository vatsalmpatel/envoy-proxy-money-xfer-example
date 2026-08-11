import { defineConfig } from 'vite'

export default defineConfig({
  server: {
    host: true,          // listen on 0.0.0.0 so the container can reach it
    hmr: {
      clientPort: 10000, // browser opens the HMR socket to Envoy, not Vite
    },
  },
})