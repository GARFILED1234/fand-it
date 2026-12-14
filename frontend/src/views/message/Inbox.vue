<script setup>
import { onMounted, ref } from 'vue'
import { api } from '../../api'
const messages = ref(), error = ref('')
onMounted(async () => {
  try { messages.value = await api.get('/messages') }
  catch(e) { error.value = e.message }
})
</script>
<template>
  <section class="panel stack">
    <RouterLink to="/">← 信息广场</RouterLink><h2>我的消息</h2>
    <p role="alert" v-if="error">{{error}}</p>
    <p v-if="messages?.length===0">暂无认领动态。</p>
    <RouterLink class="note" v-for="m in messages" :key="m.id" :to="'/items/'+m.itemId">{{m.body}} ↗</RouterLink>
  </section>
</template>
