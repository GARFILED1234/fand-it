<script setup>
import { ref } from 'vue'
import { api, user, changePassword } from '../api'

const nickname = ref(user.value.nickname)
const current = ref(''), next = ref(''), repeat = ref('')
const busy = ref(false), saved = ref(false), error = ref(''), passwordError = ref('')

async function save() {
  if (busy.value) return
  busy.value = true
  saved.value = false
  error.value = ''
  const account = user.value
  try {
    const result = await api.put('/users/me', {nickname:nickname.value})
    if (user.value === account) {
      user.value = result
      nickname.value = result.nickname
      saved.value = true
    }
  } catch (e) { error.value = e.message }
  finally { busy.value = false }
}

async function updatePassword() {
  if (busy.value) return
  passwordError.value = ''
  if (next.value !== repeat.value) {
    passwordError.value = '两次输入的新密码不一致'
    return
  }
  busy.value = true
  try { await changePassword(current.value, next.value) }
  catch (e) { passwordError.value = e.message }
  finally { busy.value = false }
}
</script>

<template>
  <section class="panel stack">
    <div class="row">
      <h2>我的账号</h2>
      <RouterLink v-if="user.role==='ADMIN'" class="btn" to="/admin/users">用户管理</RouterLink>
    </div>
    <p class="note">{{user.username}} · {{user.role==='ADMIN' ? '管理员' : '普通用户'}} · #{{user.id}}</p>
    <form class="stack" @submit.prevent="save">
      <label>昵称
        <input v-model.trim="nickname" maxlength="40" required :disabled="busy" @input="saved=false">
      </label>
      <small>昵称最多 40 字。登录时仍使用原用户名。</small>
      <p v-if="error" role="alert">{{error}}</p>
      <p v-if="saved" role="status">昵称已更新</p>
      <button class="btn" :disabled="busy || !nickname || nickname===user.nickname">保存昵称</button>
    </form>
    <form class="stack password" @submit.prevent="updatePassword">
      <h3>修改密码</h3>
      <small>修改成功后，所有设备都需要重新登录。</small>
      <input type="hidden" autocomplete="username" :value="user.username">
      <label>当前密码<input type="password" autocomplete="current-password" v-model="current" required maxlength="128"></label>
      <label>新密码<input type="password" autocomplete="new-password" v-model="next" required minlength="8" maxlength="128" placeholder="8 至 128 位"></label>
      <label>确认新密码<input type="password" autocomplete="new-password" v-model="repeat" required minlength="8" maxlength="128"></label>
      <p v-if="passwordError" role="alert">{{passwordError}}</p>
      <button class="btn" :disabled="busy">更新密码并退出</button>
    </form>
  </section>
</template>

<style scoped>
.panel { max-width:560px }
.row { justify-content:space-between }
.password { margin-top:12px; padding-top:16px; border-top:1px solid #dfe8e5 }
.password h3 { margin:0 }
</style>
