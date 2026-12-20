import axios from 'axios'
import { computed, ref } from 'vue'
import { names } from './catalog'

// Extended endpoints are supplied only by the separate board preview server.
export const boardPreview = import.meta.env.VITE_BOARD_PREVIEW === '1'
export const visionEnabled = ref(false)
const store = sessionStorage
const key = 'fandit-token'
export const demo = ref(false),
  user = ref(null),
  notice = ref('')
export const actor = computed(() => user.value?.id)
export const displayName = (id) =>
  user.value?.id === id ? user.value.nickname : names[id] || '用户 #' + id
export const api = axios.create({ baseURL: '/api', timeout: 8000 })
export function clearSession(message = '') {
  user.value = null
  store.removeItem(key)
  if (demo.value) store.setItem('demo-id', '0')
  notice.value = message
}
api.interceptors.request.use((config) => {
  const token = store.getItem(key)
  if (demo.value && actor.value) config.headers['X-Demo-User'] = actor.value
  else if (
    !demo.value &&
    token &&
    !['/health', '/auth/login', '/auth/register'].includes(config.url)
  )
    config.headers.Authorization = 'Bearer ' + token
  return config
})
api.interceptors.response.use(
  (response) => response.data,
  (err) => {
    const status = err.response?.status
    if (
      status === 401 &&
      store.getItem(key) &&
      err.config?.headers.Authorization === 'Bearer ' + store.getItem(key)
    )
      clearSession('登录已失效，请重新登录。')
    const message =
      err.response?.data?.message ||
      {
        401: '用户名或密码不正确',
        403: '当前账号没有操作权限',
        404: '未找到记录或接口',
        409: '状态已变化，请刷新后重试',
      }[status] ||
      '服务暂时不可用，请检查后端是否启动。'
    return Promise.reject(Object.assign(new Error(message), { status }))
  }
)

export function switchDemo(id) {
  if (!demo.value || !names[id]) return
  store.setItem('demo-id', id)
  user.value = {
    id,
    username: 'demo' + id,
    nickname: store.getItem('nickname:' + id) || names[id],
    role: 'USER',
  }
}
export async function restore() {
  try {
    const health = await api.get('/health', { timeout: 2500 })
    demo.value = health.identity === 'demo'
    visionEnabled.value = health.vision === 'deepseek'
    if (demo.value) switchDemo(Number(store.getItem('demo-id') ?? 1))
    else if (store.getItem(key)) user.value = await api.get('/auth/me')
  } catch (e) {
    if (!notice.value) notice.value = e.message
  }
}
export async function login(input) {
  const data = await api.post('/auth/login', input)
  store.setItem(key, data.token)
  user.value = data.user
  notice.value = ''
}
export async function logout() {
  if (!demo.value) await api.post('/auth/logout')
  clearSession('已退出登录')
}
export async function editProfile(nickname) {
  if (demo.value) {
    store.setItem('nickname:' + actor.value, nickname)
    user.value = { ...user.value, nickname }
  } else {
    const account = user.value
    const updated = await api.put('/users/me', { nickname })
    if (user.value === account) user.value = updated
  }
}
export async function changePassword(currentPassword, newPassword) {
  const token = store.getItem(key)
  await api.put('/users/me/password', { currentPassword, newPassword })
  if (token === store.getItem(key)) clearSession('密码已更新，所有设备已退出，请重新登录。')
}

// Keep the original array response compatible with older local services.
export async function fetchItems(params = {}, signal) {
  const get = (page) => api.get('/items', { params: { ...params, page, size: 50 }, signal })
  const first = await get(1)
  if (Array.isArray(first)) return { items: first, limited: first.length >= 100 }
  const items = [...first.items]
  for (let page = 2; page <= first.pages; page++) items.push(...(await get(page)).items)
  return { items, limited: false }
}

export function previewEdit(item) {
  if (!demo.value || item.ownerId !== actor.value || item.status !== 'OPEN') return item
  const saved = JSON.parse(store.getItem('fandit:edit:' + actor.value + ':' + item.id) || 'null')
  return saved?.original === JSON.stringify(item)
    ? { ...item, ...saved.fields, preview: true }
    : item
}
export async function saveEdit(item, fields) {
  if (!demo.value) return api.patch('/items/' + item.id, fields)
  store.setItem(
    'fandit:edit:' + actor.value + ':' + item.id,
    JSON.stringify({ original: JSON.stringify(item), fields })
  )
}
