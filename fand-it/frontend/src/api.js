import axios from 'axios'
import { ref } from 'vue'
export const actor = ref(Number(sessionStorage.getItem('demo-id')) || 1)
export const api = axios.create({ baseURL: '/api', timeout: 8000 })
api.interceptors.request.use(config => {
  config.headers['X-Demo-User'] = actor.value
  return config
})
api.interceptors.response.use(response => response.data, error =>
  Promise.reject(new Error(error.response?.data?.message || '服务暂时不可用，请检查后端是否启动。'))
)
