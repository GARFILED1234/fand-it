<script setup>
import {ref,computed} from 'vue'
import AsyncState from '../../components/AsyncState.vue'
import {api,boardPreview} from '../../api'
import {useFeed} from '../../useFeed'
import {useRouter} from 'vue-router'
const router=useRouter(),tab=ref('全部')
const {data,loading,error,load}=useFeed(()=>'/messages')
const filters={'全部':()=>true,'未读':m=>!m.read,'已读':m=>m.read,'匹配提醒':m=>m.body.startsWith('可能匹配')}
const rows=computed(()=>data.value.filter(filters[tab.value]))
async function read(m,open=false){
  try{
    if(boardPreview && !m.read) await api.put('/messages/'+m.id+'/read')
    if(boardPreview) m.read=true
    if(open) router.push('/items/'+m.itemId)
  }catch(e){error.value=e.message}
}
</script>
<template>
<section class="panel stack">
  <h2>我的消息</h2>
  <div class="feedbar">
    <template v-if="boardPreview"><button v-for="name in Object.keys(filters)" :key="name" :class="{btn:name===tab}" @click="tab=name">{{name}}</button></template>
    <button @click="load">刷新</button>
  </div>
  <small v-if="boardPreview">最近 50 条 · {{data.filter(filters.未读).length}} 条未读 · 匹配提醒仅供参考，请核实物品特征。</small>
  <AsyncState v-if="loading || error || !rows.length" :loading="loading" :error="error" :empty="tab==='全部'?'暂无认领动态':'暂无'+tab+'消息'" @retry="load"/>
  <template v-else>
    <div v-for="m in rows" :key="m.id" class="feedrow">
      <div><RouterLink :to="'/items/'+m.itemId" custom v-slot="{href}"><a :href="href" @click.prevent="read(m,true)">{{m.body}}</a></RouterLink>
        <br v-if="m.time"><small v-if="m.time">{{m.time.slice(0,16)}}</small></div>
      <template v-if="boardPreview"><button v-if="!m.read" @click="read(m)">标为已读</button><small v-else>已读</small></template>
    </div>
  </template>
</section>
</template>
