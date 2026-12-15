<script setup>
import ExamplePhoto from '../../components/ExamplePhoto.vue'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Search, MapPin, Headphones, Notebook, CupSoda, ShoppingBag, Package, Umbrella, ArrowUpRight } from 'lucide-vue-next'
import { api, actor } from '../../api'
import { categories, locations, states, names } from '../../catalog'
const route=useRoute(), router=useRouter()
const mine=route.path==='/mine'
const kind=ref(''), category=ref(0), area=ref(0), status=ref(''), q=ref('')
const list=ref([]), busy=ref(true), error=ref('')
const icons = [Package, Headphones, CupSoda, Notebook, ShoppingBag, Package]
const results=computed(()=>list.value.filter(item=>
  (!mine || item.ownerId===actor.value) && (!area.value || item.locationId===area.value)
  && (!status.value || item.status===status.value)))
function search(reset=false) {
  if(reset) q.value=''
  const query=reset ? {} : {kind:kind.value||undefined,category:category.value||undefined,
    area:area.value||undefined,status:status.value||undefined,q:q.value.trim()||undefined}
  router.replace({path:route.path,query})
}
let generation=0
async function load() {
  const id=++generation
  busy.value=true
  error.value=''
  try {
    const data=await api.get('/items',{params:{kind:kind.value,category:category.value,q:q.value.trim()}})
    if(id===generation) list.value=data
  } catch(e) {
    if(id===generation) error.value=e.message
  } finally {
    if(id===generation) busy.value=false
  }
}
watch(()=>route.query, query=>{
  if(route.path!==(mine?'/mine':'/')) return
  kind.value=['LOST','FOUND'].includes(query.kind)?query.kind:''
  category.value=categories[Number(query.category)]?Number(query.category):0
  area.value=locations[Number(query.area)]?Number(query.area):0
  status.value=Object.hasOwn(states,query.status)?query.status:''
  q.value=typeof query.q==='string'?query.q:''
  load()
},{immediate:true})
</script>
<template>
  <section class="banner" :class="{personal:mine}">
    <div class="eyebrow">{{mine?names[actor]+'　/　演示身份':'天津大学　/　北洋园校区'}}</div>
    <h1>{{mine?'我的发布':'你在找什么？'}}</h1>
    <form class="search" @submit.prevent="search()">
      <Search :size="20"/><input type="search" v-model="q" placeholder="搜索物品名称或描述" aria-label="关键词" maxlength="100" @search="search()">
      <button class="btn">搜索</button>
    </form>
    <RouterLink v-if="!mine" class="explore" to="/map?source=board">按建筑查看校园地图 <ArrowUpRight :size="16"/></RouterLink>
    <small v-else>仅显示当前身份在最近 100 条匹配记录中的发布。</small>
  </section>
  <div class="toolbar">
    <div class="tabs">
      <button v-for="(label,key) in {'':'全部信息',LOST:'寻物',FOUND:'招领'}" :key="key"
        :aria-pressed="kind===key" :class="{active:kind===key}" @click="kind=key;search()">{{label}}</button>
    </div>
    <div class="refine">
      <select v-model="category" aria-label="分类" @change="search()">
        <option v-for="(name,i) in categories" :key="i" :value="i">{{name}}</option>
      </select>
      <select v-model="area" aria-label="区域" @change="search()">
        <option v-for="(name,i) in locations" :key="i" :value="i">{{name||'全部区域'}}</option>
      </select>
      <select v-model="status" aria-label="状态" @change="search()">
        <option value="">全部状态</option><option v-for="(value,key) in states" :key="key" :value="key">{{value}}</option>
      </select>
    </div>
  </div>
  <p v-if="busy" role="status" class="note">正在加载…</p>
  <p v-else-if="error" role="alert" class="note">{{error}} <button @click="load">重试</button></p>
  <template v-else>
    <div class="summary"><small aria-live="polite">{{results.length}} 条信息 · 最新发布优先{{list.length===100?' · 仅检索最近 100 条匹配记录':''}}</small>
      <button v-if="Object.keys(route.query).length || q" @click="search(true)">清空筛选</button>
    </div>
    <section v-if="!results.length" class="empty">
      <Package :size="36"/><h3>没有找到符合条件的信息</h3>
      <RouterLink to="/publish">发布一条新信息 →</RouterLink>
    </section>
    <section v-else class="grid">
      <RouterLink v-for="item in results" :key="item.id" class="tile" :to="{path:'/items/'+item.id,state:{board:route.fullPath}}">
        <ExamplePhoto :item="item" style="--photo-size:clamp(80px,8vw,102px)">
          <div class="art" :class="'cat'+item.categoryId">
            <component :is="item.title.includes('伞') ? Umbrella : icons[item.categoryId]" :size="42" :stroke-width="1.45"/>
          </div>
        </ExamplePhoto>
        <div class="info">
          <strong :class="item.kind">{{item.kind==='LOST'?'寻物':'招领'}}</strong>
          <small> · {{states[item.status]}}</small>
          <h3>{{item.title}}</h3>
          <small><MapPin :size="13"/> {{locations[item.locationId]}}　{{item.eventDate}}</small>
        </div>
      </RouterLink>
    </section>
  </template>
</template>
