import { createApp } from 'vue'
import { createPinia } from 'pinia'
import Antd from 'ant-design-vue'
import 'ant-design-vue/dist/reset.css'
import dayjs from 'dayjs'
import 'dayjs/locale/zh-cn'

import App from './App.vue'
import router from './router'
import { configureHttp } from './lib/http'
import { useAuthStore } from './stores/auth'
import './style.css'

dayjs.locale('zh-cn')

const app = createApp(App)
const pinia = createPinia()

app.use(pinia)
app.use(Antd)

configureHttp({
  onSessionCleared: () => {
    useAuthStore(pinia).clearSession()
  },
})

app.use(router)
app.mount('#app')
