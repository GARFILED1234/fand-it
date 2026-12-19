<script setup>
import {ref,computed} from 'vue'
import AsyncState from '../../components/AsyncState.vue'
import {api} from '../../api'
import {useFeed} from '../../useFeed'
import {useRouter} from 'vue-router'
const router=useRouter(),tab=ref('全部')
const {data,loading,error,load}=useFeed(()=>'/messages')
// E2 契约：消息含 read、time。旧版默认后端尚未返回 read 时降级为纯列表。
const hasRead=computed(()=>data.value.length===0 || data.value.some(m=>typeof m.read==='boolean'))
const filters={'全部':()=>true,'未读':m=>!m.read,'已读':m=>m.read,'匹配提醒':m=>m.body.startsWith('可能匹配')}
const tabs=computed(()=>hasRead.value?Object.keys(filters):['全部','匹配提醒'])
const unread=computed(()=>data.value.filter(m=>!m.read).length)
const rows=computed(()=>data.value.filter(filters[tab.value] || (()=>true)))
async function read(m,open=false){
  try{
    if(typeof m.read==='boolean' && !m.read) await api.put('/messages/'+m.id+'/read')
    if(typeof m.read==='boolean') m.read=true
    if(open) router.push('/items/'+m.itemId)
  }catch(e){error.value=e.message}
}
</script>
<template>
<section class="panel stack">
  <h2>我的消息</h2>
  <div class="feedbar">
    <button v-for="name in tabs" :key="name" :class="{btn:name===tab}" @click="tab=name">{{name}}</button>
    <button @click="load">刷新</button>
  </div>
  <small v-if="hasRead">最近 50 条 · {{unread}} 条未读 · 匹配提醒仅供参考，请核实物品特征。</small>
  <small v-else>最近 50 条 · 匹配提醒仅供参考，请核实物品特征。</small>
  <AsyncState v-if="loading || error || !rows.length" :loading="loading" :error="error" :empty="tab==='全部'?'暂无认领动态':'暂无'+tab+'消息'" @retry="load"/>
  <template v-else>
    <div v-for="m in rows" :key="m.id" class="feedrow">
      <div><RouterLink :to="'/items/'+m.itemId" custom v-slot="{href}"><a :href="href" @click.prevent="read(m,true)">{{m.body}}</a></RouterLink>
        <br v-if="m.time"><small v-if="m.time">{{m.time.slice(0,16)}}</small></div>
      <template v-if="hasRead"><button v-if="!m.read" @click="read(m)">标为已读</button><small v-else>已读</small></template>
    </div>
  </template>
</section>
</template>
