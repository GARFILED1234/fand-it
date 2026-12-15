<script setup>
import { onMounted, ref } from 'vue'
import { MailOpen, ChevronRight } from 'lucide-vue-next'
import { api, actor } from '../../api'
import { names } from '../../catalog'
const messages=ref([]), error=ref(''), loading=ref(true)
async function load(){
  loading.value=true
  error.value=''
  try { messages.value=await api.get('/messages') }
  catch(e){ error.value=e.message }
  finally { loading.value=false }
}
onMounted(load)
</script>
<template>
  <section class="panel stack">
    <RouterLink to="/">← 信息广场</RouterLink>
    <div class="row"><h2>我的消息</h2><button :disabled="loading" @click="load">刷新</button></div>
    <small>{{names[actor]}} · 最近 50 条认领动态</small>
    <p v-if="loading" role="status">正在加载消息…</p>
    <p v-else-if="error" role="alert">{{error}} <button @click="load">重试</button></p>
    <div v-else-if="!messages.length" class="empty">
      <MailOpen :size="36"/><h3>暂无认领动态</h3><small>收到申请或审核结果时，会显示在这里。</small>
    </div>
    <template v-else>
      <RouterLink class="note" v-for="m in messages" :key="m.id" :to="'/items/'+m.itemId">{{m.body}}<ChevronRight :size="17"/></RouterLink>
    </template>
  </section>
</template>
<style scoped>
.row,.note {display:flex;align-items:center;justify-content:space-between;gap:10px}
.note:hover {background:#e2f4ee}
.note svg {flex:none}
</style>
