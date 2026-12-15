<script setup>
import { ref } from 'vue'
import { api, login, loginNotice } from '../api'

const emit = defineEmits(['close', 'success'])
const register = ref(false), busy = ref(false), error = ref('')
const username = ref(''), password = ref('')

function switchMode() {
  register.value = !register.value
  error.value = password.value = ''
}
async function submit() {
  if (busy.value) return
  busy.value = true
  error.value = ''
  const input = { username: username.value, password: password.value }
  try {
    if (register.value) {
      await api.post('/auth/register', input)
      register.value = false
    }
    await login(input)
    emit('success')
  } catch (e) { error.value = e.message }
  finally { busy.value = false }
}
</script>
<template>
  <form class="panel stack" @submit.prevent="submit">
    <div class="row">
      <h2>{{register ? '创建账号' : '登录寻迹'}}</h2>
      <button type="button" :disabled="busy" @click="emit('close')">取消</button>
    </div>
    <p v-if="loginNotice && !register" class="note" role="status">{{loginNotice}}</p>
    <label>用户名
      <input v-model.trim="username" autocomplete="username" required pattern="[A-Za-z0-9_]{3,32}"
        maxlength="32" title="3 至 32 位字母、数字或下划线" placeholder="3 至 32 位字母、数字或下划线">
    </label>
    <label>密码
      <input v-model="password" type="password" required minlength="8" maxlength="128"
        :autocomplete="register ? 'new-password' : 'current-password'" placeholder="8 至 128 位，请勿复用真实密码">
    </label>
    <p v-if="error" role="alert">{{error}}</p>
    <button class="btn" :disabled="busy">{{register ? '注册并登录' : '登录账号'}}</button>
    <button type="button" :disabled="busy" @click="switchMode">{{register ? '已有账号，去登录' : '注册新账号'}}</button>
  </form>
</template>
<style scoped>
.panel { max-width:460px }
.row { justify-content:space-between }
</style>
