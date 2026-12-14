<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { MapPinCheck, Plus, Mail } from 'lucide-vue-next'
import { user, authOpen, restore, logout } from './api'
import Login from './views/Login.vue'

const route = useRoute(), router = useRouter()
const ready = ref(false), busy = ref(false), error = ref('')
const restricted = computed(() => ['/publish', '/messages'].includes(route.path))
onMounted(async () => {
  try { await restore() }
  catch (e) { error.value = e.message }
  finally { ready.value = true }
})
async function signOut() {
  busy.value = true
  try {
    await logout()
    error.value = ''
    await router.replace('/')
  } catch (e) { error.value = '退出未确认，请重试。' + e.message }
  finally { busy.value = false }
}
function closeLogin() {
  authOpen.value = false
  if (restricted.value) router.replace('/')
}
</script>
<template>
  <header><nav class="wrap">
    <RouterLink class="brand" to="/" @click="authOpen=false"><MapPinCheck :size="30"/>寻迹 <small>FandIt</small></RouterLink>
    <template v-if="user">
      <RouterLink class="mail" to="/messages"><Mail :size="18"/>消息</RouterLink>
      <span class="nickname">{{ user.nickname }}</span>
      <button :disabled="busy" @click="signOut">退出</button>
    </template>
    <button v-else-if="ready" @click="authOpen=true">登录</button>
    <RouterLink class="btn" to="/publish"><Plus :size="17"/>发布</RouterLink>
  </nav></header>
  <main class="wrap">
    <p v-if="error" role="alert">{{error}}</p>
    <p v-if="!ready">正在检查登录状态…</p>
    <Login v-else-if="!user && (authOpen || restricted)" @close="closeLogin" @success="error=''" />
    <RouterView v-else :key="$route.fullPath + ':' + user?.id"/>
  </main>
  <footer class="wrap">寻迹 · 校园失物招领　/　本地开发，请使用虚构资料及专用测试密码。</footer>
</template>
<style scoped>
.nickname { max-width:10em; overflow:hidden; text-overflow:ellipsis; white-space:nowrap }
@media(max-width:620px) { .nickname {display:none} }
</style>
