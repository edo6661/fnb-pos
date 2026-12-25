import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { VueQueryPlugin, QueryClient } from '@tanstack/vue-query'
import App from './App.vue'
import { router } from './app/router'
import { i18n } from './i18n'
import './style.css'

// a tab left open during a deploy asks for page chunks that no longer exist; load the new build once
window.addEventListener('vite:preloadError', () => {
  const lastReload = Number(sessionStorage.getItem('kopinusa:chunk-reload') ?? 0)
  if (Date.now() - lastReload < 10_000) return
  sessionStorage.setItem('kopinusa:chunk-reload', String(Date.now()))
  window.location.reload()
})

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      retry: 1,
      refetchOnWindowFocus: false,
    },
  },
})

const app = createApp(App)
app.use(createPinia())
app.use(router)
app.use(VueQueryPlugin, { queryClient })
app.use(i18n)
app.mount('#app')
