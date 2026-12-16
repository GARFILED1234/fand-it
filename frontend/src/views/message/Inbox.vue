<script setup>
import { onMounted, ref } from 'vue'
import { ChevronRight } from 'lucide-vue-next'
import AsyncState from '../../components/AsyncState.vue'
import { api, actor, displayName } from '../../api'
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
    <small>{{displayName(actor)}} · 最近 50 条认领动态</small>
    <AsyncState v-if="loading || error || !messages.length" :loading="loading" :error="error" empty="暂无认领动态" :count="1" @retry="load"><small>收到申请或审核结果时，会显示在这里。</small></AsyncState>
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
