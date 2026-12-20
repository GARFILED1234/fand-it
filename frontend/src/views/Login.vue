<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api, login, notice, demo, switchDemo } from '../api'
import { names } from '../catalog'
const route = useRoute(),
  router = useRouter(),
  register = route.path === '/register'
const username = ref(''),
  password = ref(''),
  repeat = ref(''),
  error = ref(''),
  busy = ref(false)
const target =
  typeof route.query.next === 'string' &&
  /^\/(mine|messages|publish|account|claims|admin(\/users)?|items\/\d+(\/edit)?)(\?|$)/.test(
    route.query.next
  )
    ? route.query.next
    : '/'
async function submit() {
  if (busy.value) return
  error.value = ''
  if (!/^[a-zA-Z0-9_]{3,32}$/.test(username.value))
    return (error.value = '用户名需为 3 至 32 位字母、数字或下划线。')
  if (!password.value.trim() || password.value.length < 8)
    return (error.value = '密码需要 8 至 128 位，不能全为空格。')
  if (register && password.value !== repeat.value) return (error.value = '两次输入的密码不一致。')
  if (demo.value) return (error.value = '当前后端只提供演示身份，请启动账号服务后再试。')
  busy.value = true
  const input = { username: username.value, password: password.value }
  try {
    if (register) await api.post('/auth/register', input)
    await login(input)
    await router.replace(target)
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}
function enter(id) {
  switchDemo(id)
  notice.value = ''
  router.replace(target)
}
</script>
<template>
  <section class="auth panel">
    <div class="cover">
      <small>天津大学 · 北洋园校区</small>
      <h2>寻迹 FandIt</h2>
    </div>
    <form class="stack" @submit.prevent="submit">
      <h2>{{ register ? '创建账号' : '欢迎回来' }}</h2>
      <small v-if="notice" role="status">{{ notice }}</small>
      <template v-if="demo">
        <div class="note">当前为演示后端。注册与密码登录需启动账号服务，请勿输入真实密码。</div>
        <div class="row">
          <button type="button" v-for="(n, i) in names.slice(1)" :key="n" @click="enter(i + 1)">
            以{{ n }}进入
          </button>
        </div>
      </template>
      <label
        >用户名<input
          autocomplete="username"
          maxlength="32"
          placeholder="3 至 32 位字母、数字或下划线"
          v-model.trim="username"
      /></label>
      <label
        >密码<input
          type="password"
          maxlength="128"
          :autocomplete="register ? 'new-password' : 'current-password'"
          placeholder="至少 8 位"
          v-model="password"
      /></label>
      <label v-if="register"
        >确认密码<input
          type="password"
          maxlength="128"
          autocomplete="new-password"
          v-model="repeat"
      /></label>
      <p v-if="error" role="alert">{{ error }}</p>
      <button class="btn" :disabled="busy">
        {{ busy ? '请稍候…' : register ? '注册并登录' : '登录' }}
      </button>
      <RouterLink :to="{ path: register ? '/login' : '/register', query: route.query }">{{
        register ? '已有账号，去登录' : '没有账号？创建账号'
      }}</RouterLink>
    </form>
  </section>
</template>
<style scoped>
.auth {
  padding: 0;
  overflow: hidden;
  max-width: 520px;
}
.cover {
  padding: 28px;
  background: #e1f4eb url('/campus-hall.svg') right bottom/51% auto no-repeat;
}
form {
  padding: 26px;
}
</style>
