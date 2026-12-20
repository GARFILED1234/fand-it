<script setup>
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { api } from '../api'

const path = '/admin/users'
const q = ref(''), filter = ref(''), results = ref(null), selected = ref(null)
const logs = ref([]), reason = ref(''), busy = ref(false), error = ref(''), notice = ref('')
const size = 10
let params = {}
const formatTime = value => new Date(value).toLocaleString('zh-CN')

async function run(task) {
  if (busy.value) return
  busy.value = true
  error.value = notice.value = ''
  try { await task() }
  catch (e) { error.value = e.message }
  finally { busy.value = false }
}

async function refresh(page) {
  const data = await api.get(path, {params:{...params,page,size}})
  if (!data.users.length && page > 1) return refresh(Math.max(1, Math.ceil(data.total/size)))
  results.value = data
}

function search(page) {
  run(async () => {
    if (page === undefined) params = {q:q.value.trim(), enabled:filter.value || undefined}
    selected.value = null
    results.value = null
    await refresh(page ?? 1)
  })
}

async function loadUser(id) {
  const [account, history] = await Promise.all([api.get(path+'/'+id),api.get(path+'/'+id+'/logs')])
  selected.value = account
  logs.value = history
  reason.value = ''
}

function toggle() {
  const account = selected.value
  const label = account.enabled ? '禁用' : '恢复'
  if (!window.confirm('确认'+label+'账号「'+account.username+'」？'+
    (account.enabled ? '该用户将从所有设备退出。' : '恢复后需重新登录。'))) return
  run(async () => {
    const updated = await api.put(path+'/'+account.id+'/status', {enabled:!account.enabled, reason:reason.value})
    selected.value = updated
    reason.value = ''
    logs.value = []
    notice.value = '账号已'+label
    await Promise.all([loadUser(account.id),refresh(results.value.page)])
  })
}

const route = useRoute()
onMounted(() => run(async () => {
  await refresh(1)
  if (/^[1-9][0-9]*$/.test(route.query.id || '')) await loadUser(route.query.id)
}))
</script>

<template>
  <section class="panel stack">
    <RouterLink to="/account">← 个人中心</RouterLink>
    <h2>用户管理</h2>
    <form class="row filters" @submit.prevent="search()">
      <input type="search" v-model="q" maxlength="40" aria-label="搜索用户" placeholder="用户名或昵称">
      <select v-model="filter" aria-label="账号状态">
        <option value="">全部状态</option><option value="true">正常</option><option value="false">已禁用</option>
      </select>
      <button class="btn" :disabled="busy">查询</button>
    </form>
    <p v-if="error" role="alert">{{error}}</p>
    <p v-if="notice" role="status">{{notice}}</p>
    <p v-if="busy">正在处理…</p>
    <section v-if="selected" class="stack note">
      <div class="row between">
        <strong>{{selected.nickname}} · #{{selected.id}}</strong>
        <button :disabled="busy" @click="selected=null">关闭详情</button>
      </div>
      <p>{{selected.username}} · {{selected.role==='ADMIN'?'管理员':'普通用户'}} · {{selected.enabled?'正常':'已禁用'}}</p>
      <small>注册于 {{formatTime(selected.createdAt)}}</small>
      <form v-if="selected.role==='USER'" class="stack" @submit.prevent="toggle">
        <label>处理原因
          <input required maxlength="200" v-model.trim="reason" placeholder="请勿填写密码、联系方式或认领证明">
        </label>
        <button :class="selected.enabled?'danger':'btn'" :disabled="busy || !reason">{{selected.enabled?'禁用账号':'恢复账号'}}</button>
      </form>
      <strong>最近的管理记录</strong>
      <small v-if="!logs.length">暂无管理记录</small>
      <div v-for="entry in logs" :key="entry.id">
        <p>{{entry.action==='USER_ENABLE'?'恢复':'禁用'}} · {{entry.reason}}</p>
        <small>管理员 #{{entry.actorId}} · {{formatTime(entry.createdAt)}}</small>
      </div>
    </section>
    <template v-if="results">
      <p v-if="!results.total">没有匹配的注册账号。</p>
      <button v-for="account in results.users" :key="account.id" class="row between entry" :disabled="busy"
        @click="run(() => loadUser(account.id))">
        <span><strong>{{account.nickname}}</strong><br><small>{{account.username}} · #{{account.id}}</small></span>
        <span :class="{danger:!account.enabled}">{{account.role==='ADMIN'?'管理员':account.enabled?'正常':'已禁用'}} ›</span>
      </button>
      <div class="row between" v-if="results.total">
        <button :disabled="busy || results.page===1" @click="search(results.page-1)">上一页</button>
        <small>第 {{results.page}} 页 · 共 {{results.total}} 人</small>
        <button :disabled="busy || results.page*size>=results.total" @click="search(results.page+1)">下一页</button>
      </div>
    </template>
  </section>
</template>

<style scoped>
.filters { flex-wrap:wrap }
.filters input { flex:1 1 160px }
.between { justify-content:space-between }
.between > :last-child { flex:none }
.entry { text-align:left; overflow-wrap:anywhere }
.danger { color:#a23718; border-color:#d7ada1 }
</style>
