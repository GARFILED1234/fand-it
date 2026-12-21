<script setup>
import {ref,computed} from 'vue'
import {api} from '../api'
import {useFeed} from '../useFeed'
import {states} from '../catalog'
import AsyncState from '../components/AsyncState.vue'
import Dropdown from '../components/Dropdown.vue'
const tabs={stats:'后台统计',users:'用户管理',posts:'违规内容管理',moderation:'处理记录'}
// 撤销申请审核暂未启用，待组内确认后与申请入口一同开放。
// tabs.withdrawals = '撤销申请'
const counts={lost:'寻物发布',found:'招领发布',returned:'已归还',pending:'待审核',approved:'待归还',hidden:'已下架'}
const actions={ITEM_HIDE:'下架帖子',ITEM_RESTORE:'恢复帖子',USER_ENABLE:'启用用户',USER_DISABLE:'停用用户'}
const tab=ref('stats'),page=ref(1),query=ref(''),filter=ref('全部帖子')
const {data,error,loading,load}=useFeed(()=>'/admin/'+tab.value+(tab.value==='users'?'?page='+page.value+'&q='+encodeURIComponent(query.value.trim()):''))
const posts=computed(()=>data.value.filter(p=>filter.value==='全部帖子'||p.status===(filter.value==='可下架'?'OPEN':'HIDDEN')))
const dialog=ref(),decision=ref({}),reason=ref(''),busy=ref(false),failure=ref('')
function ask(row){
  const user=tab.value==='users'
  decision.value={
    name:user?row.username:row.title,
    title:user?(row.enabled?'停用用户':'启用用户'):(row.status==='OPEN'?'下架帖子':'恢复帖子'),
    url:user?'/admin/users/'+row.id+'/status':'/admin/posts/'+row.id,
    change:user?{enabled:!row.enabled}:{hidden:row.status==='OPEN'}
  }
  failure.value=reason.value=''
  dialog.value.showModal()
}
async function submit(){
  if(busy.value || !reason.value.trim())return
  busy.value=true
  try{
    await api.put(decision.value.url,{...decision.value.change,reason:reason.value.trim()})
    dialog.value.close()
    await load()
  }catch(e){failure.value=e.message; if(e.status===409) await load()}
  finally{busy.value=false}
}
</script>
<template>
<section class="panel stack admin">
  <h2>管理后台</h2>
  <div class="feedbar">
    <button v-for="(name,key) in tabs" :key="key" :class="{btn:key===tab}" @click="tab=key">{{name}}</button>
    <button @click="load">刷新</button>
  </div>
  <input v-if="tab==='users'" v-model="query" maxlength="40" placeholder="搜索用户名或昵称" aria-label="搜索用户" @input="page=1">
  <Dropdown v-if="tab==='posts'" label="帖子状态" v-model="filter" :options="['全部帖子','可下架','已下架']"/>
  <AsyncState v-if="loading || (error && tab!=='stats')" :error="error" :loading="loading" @retry="load"/>
  <template v-else-if="tab==='stats'">
    <div class="metrics"><div v-for="(label,key) in counts" :key="key">{{label}}<strong>{{error ? 0 : (data[key] ?? 0)}}</strong></div></div>
    <p v-if="error" role="alert">暂时无法读取统计数据，当前显示为 0。<button @click="load">重试</button></p>
    <small>发布量含下架帖子。已归还仅计完成交付的招领帖，每帖计一次。</small>
  </template>
  <template v-else-if="tab==='users'">
    <div class="feedrow" v-for="u in data.users" :key="u.id">
      <div>{{u.nickname}} · {{u.username}}<br><small>#{{u.id}} · {{u.role==='ADMIN'?'管理员':'普通用户'}} · {{u.enabled?'正常':'已停用'}}</small></div>
      <button v-if="u.role!=='ADMIN'" @click="ask(u)">{{u.enabled?'停用':'启用'}}</button>
      <RouterLink :to="{path:'/admin/users',query:{id:u.id}}">详情与记录 ›</RouterLink>
    </div>
    <div class="feedbar"><button :disabled="page<=1" @click="page--">上一页</button>第 {{page}} 页 · 共 {{data.total}} 人<button :disabled="page*data.size>=data.total" @click="page++">下一页</button></div>
  </template>
  <template v-else-if="tab==='posts'">
    <small>仅开放中的帖子可下架。审核、交接和已归还记录受保护。</small>
    <p v-if="!posts.length">暂无符合条件的帖子</p>
    <div class="feedrow" v-for="p in posts" :key="p.id">
      <div><strong>#{{p.id}} {{p.title}}</strong><p>{{p.description}}</p><small>用户 #{{p.ownerId}} · {{states[p.status] || '已下架'}}</small></div>
      <button v-if="['OPEN','HIDDEN'].includes(p.status)" @click="ask(p)">{{p.status==='OPEN'?'下架':'恢复'}}</button>
    </div>
  </template>
  <template v-else>
    <small>最近 100 条成功操作，含用户与帖子处理。</small>
    <p v-if="!data.length">暂无处理记录</p>
    <div v-for="(log,i) in data" :key="i" class="feedrow"><div>{{actions[log.action]}} #{{log.target}} · {{log.reason}}<br><small>操作人 #{{log.actor}} · {{log.time.slice(0,19)}}</small></div></div>
  </template>
  <dialog ref="dialog" @cancel="busy && $event.preventDefault()">
    <form class="stack" @submit.prevent="submit">
      <strong>{{decision.title}} · {{decision.name}}</strong>
      <textarea v-model="reason" required maxlength="200" placeholder="填写处理原因" aria-label="处理原因"/>
      <p role="alert">{{failure}}</p>
      <div class="feedbar"><button type="button" :disabled="busy" @click="dialog.close()">取消</button>
      <button class="btn" :disabled="busy || !reason.trim()">确认{{decision.title}}</button></div>
    </form>
  </dialog>
</section>
</template>
<style scoped>
.admin{max-width:920px}
.metrics{display:grid;grid-template-columns:repeat(auto-fit,minmax(145px,1fr));gap:14px}
.metrics div{padding:22px;background:#eff8f4;border-radius:16px}
.metrics strong{display:block;font-size:32px;color:#076452;margin-top:10px}
dialog{width:min(420px,92vw);border:none;padding:26px;border-radius:18px;color:inherit}
dialog::backdrop{background:#163b3566}
</style>
