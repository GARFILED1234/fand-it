<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { MapPinCheck, Plus, Mail } from 'lucide-vue-next'
import { user, authOpen, loginNotice, restore, logout } from './api'
import Login from './views/Login.vue'

const route = useRoute(), router = useRouter()
const ready = ref(false), busy = ref(false), error = ref('')
const restricted = computed(() => route.meta.login)
onMounted(async () => {
  try { await restore() }
  catch (e) { if (!loginNotice.value) error.value = e.message }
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
function dismissLogin() {
  authOpen.value = false
  loginNotice.value = ''
}
function closeLogin() {
  dismissLogin()
  if (restricted.value) router.replace('/')
}
</script>
<template>
  <header><nav class="wrap">
    <RouterLink class="brand" to="/" @click="dismissLogin"><MapPinCheck :size="30"/>寻迹 <small>FandIt</small></RouterLink>
    <template v-if="user">
      <RouterLink class="mail" to="/messages"><Mail :size="18"/>消息</RouterLink>
      <RouterLink class="account" to="/account" aria-label="我的账号">
        <span class="nickname">{{ user.nickname }}</span><span class="compact">我的</span>
      </RouterLink>
      <button :disabled="busy" @click="signOut">退出</button>
    </template>
    <button v-else-if="ready" @click="authOpen=true">登录</button>
    <RouterLink class="btn" to="/publish"><Plus :size="17"/>发布</RouterLink>
  </nav></header>
  <main class="wrap">
    <p v-if="error" role="alert">{{error}}</p>
    <p v-if="!ready">正在检查登录状态…</p>
    <Login v-else-if="!user && (authOpen || restricted)" @close="closeLogin" @success="error=''" />
    <section v-else-if="route.meta.admin && user?.role !== 'ADMIN'" class="panel stack">
      <p role="alert">仅管理员可以访问用户管理。</p>
      <RouterLink to="/">返回信息广场</RouterLink>
    </section>
    <RouterView v-else :key="$route.fullPath + ':' + user?.id"/>
  </main>
  <footer class="wrap">寻迹 · 校园失物招领　/　本地开发，请使用虚构资料及专用测试密码。</footer>
</template>
<style scoped>
.compact { display:none }
.account { display:flex; min-width:0 }
.nickname { max-width:10em; overflow:hidden; text-overflow:ellipsis; white-space:nowrap }
@media(max-width:620px) { .nickname {display:none} .compact {display:inline} nav button, .mail, .account {font-size:13px; padding:6px 3px} }
</style>
