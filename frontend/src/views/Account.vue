<script setup>
import { ref } from 'vue'
import { user, editProfile, logout, changePassword, demo } from '../api'
import ConfirmDialog from '../components/ConfirmDialog.vue'
const nickname = ref(user.value?.nickname),
  current = ref(''),
  next = ref(''),
  repeat = ref('')
const confirm = ref(),
  busy = ref(false),
  error = ref(''),
  success = ref('')
async function run(action) {
  if (busy.value) return
  busy.value = true
  error.value = success.value = ''
  try {
    if (action === 'save') {
      if (!nickname.value) return (error.value = '请输入昵称。')
      await editProfile(nickname.value)
      success.value = demo.value ? '演示昵称已保存至当前标签页。' : '个人资料已更新。'
      return
    }
    if (action === 'logout') {
      if (await confirm.value.ask('确认退出当前账号？', '退出登录')) await logout()
      return
    }
    if (next.value !== repeat.value) return (error.value = '两次输入的新密码不一致。')
    if (!next.value.trim() || next.value === current.value)
      return (error.value = '请设置不同于原密码的新密码。')
    if (await confirm.value.ask('修改后所有设备都需要重新登录，确认修改？', '确认修改'))
      await changePassword(current.value, next.value)
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}
</script>
<template>
  <section class="panel stack" v-if="user">
    <div class="row">
      <h2>个人中心</h2>
      <button style="margin-left: auto" :disabled="busy" @click="run('logout')">退出登录</button>
    </div>
    <div class="note">
      <b>{{ user.nickname }}</b
      >　@{{ user.username }}　·　{{
        demo ? '演示身份' : user.role === 'ADMIN' ? '管理员' : '普通用户'
      }}
    </div>
    <div class="row">
      <RouterLink v-if="user.role === 'ADMIN'" to="/admin/users">用户管理</RouterLink
      ><RouterLink to="/mine">我的发布 ↗</RouterLink
      ><RouterLink to="/messages">我的消息 ↗</RouterLink>
    </div>
    <form class="stack" @submit.prevent="run('save')">
      <label>昵称<input v-model.trim="nickname" maxlength="40" required /></label>
      <button class="btn" :disabled="busy">保存资料</button>
    </form>
    <p role="status" v-if="success">{{ success }}</p>
    <p role="alert" v-if="error">{{ error }}</p>
    <h3>修改密码</h3>
    <small v-if="demo">演示身份没有密码。连接账号服务后可修改密码。</small>
    <form v-else class="stack" @submit.prevent="run('password')">
      <label
        >当前密码<input
          type="password"
          required
          maxlength="128"
          autocomplete="current-password"
          v-model="current"
      /></label>
      <label
        >新密码<input
          type="password"
          required
          minlength="8"
          maxlength="128"
          autocomplete="new-password"
          v-model="next"
      /></label>
      <label
        >确认新密码<input
          type="password"
          required
          maxlength="128"
          autocomplete="new-password"
          v-model="repeat"
      /></label>
      <button :disabled="busy">更新密码</button>
    </form>
    <ConfirmDialog ref="confirm" />
  </section>
</template>
