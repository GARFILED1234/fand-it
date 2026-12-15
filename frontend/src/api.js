import axios from 'axios'
import { computed, ref } from 'vue'

export const user = ref(null)
export const actor = computed(() => user.value?.id)
export const authOpen = ref(false)
export const loginNotice = ref('')
export const api = axios.create({ baseURL: '/api', timeout: 8000 })
const key = 'fandit-token'

function clearSession() {
  sessionStorage.removeItem(key)
  user.value = null
}

api.interceptors.request.use(config => {
  const token = sessionStorage.getItem(key)
  if (token && !['/auth/login', '/auth/register'].includes(config.url)) {
    config.headers.Authorization = 'Bearer ' + token
  }
  return config
})

api.interceptors.response.use(response => response.data, error => {
  const token = sessionStorage.getItem(key)
  if (error.response?.status === 401 && token &&
      error.config?.headers.Authorization === 'Bearer ' + token) {
    clearSession()
    loginNotice.value = '登录已失效，请重新登录。'
    authOpen.value = true
  }
  return Promise.reject(new Error(error.response?.data?.message || '服务暂时不可用，请检查后端是否启动。'))
})

export async function restore() {
  if (sessionStorage.getItem(key)) user.value = await api.get('/auth/me')
}

export async function login(credentials) {
  const result = await api.post('/auth/login', credentials)
  sessionStorage.setItem(key, result.token)
  loginNotice.value = ''
  user.value = result.user
  authOpen.value = false
}

export async function logout() {
  await api.post('/auth/logout')
  clearSession()
}

export async function changePassword(currentPassword, newPassword) {
  const token = sessionStorage.getItem(key)
  await api.put('/users/me/password', {currentPassword, newPassword})
  if (token === sessionStorage.getItem(key)) {
    clearSession()
    loginNotice.value = '密码已更新，所有设备已退出。请使用新密码登录。'
    authOpen.value = true
  }
}
