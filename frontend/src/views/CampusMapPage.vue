<script setup>
import Dropdown from '../components/Dropdown.vue'
import { ref, computed, reactive, nextTick, watch } from 'vue'
import { useRoute } from 'vue-router'
import { fetchItems, previewEdit } from '../api'
import { categories as boardCategories, states } from '../catalog'
import { Search, Plus, X, MapPinCheck } from 'lucide-vue-next'
import { createBlocks } from '../data/campusBlocks'
import { findPlace } from '../campus'
import { categories as exampleCategories } from '../data/lostItems'
import CampusMap from '../components/CampusMap.vue'
import LostFoundList from '../components/LostFoundList.vue'
import RegionZoomPreview from '../components/RegionZoomPreview.vue'
import PublishModal from '../components/PublishModal.vue'

const route=useRoute()
const boardMode=computed(()=>route.query.source==='board')
const categories=computed(()=>boardMode.value?boardCategories.slice(1):exampleCategories)
const examples=reactive(createBlocks())
const posts=ref([])
const blocks=computed(()=>boardMode.value?posts.value:examples)
const loading=ref(false), failure=ref(''), skipped=ref(0)
const keyword=ref(''), category=ref(''), selected=ref(null), hover=ref(null), active=ref('')
const map=ref(), modal=ref(), list=ref()
const results=computed(()=>{
  const q=keyword.value.trim().toLowerCase()
  return blocks.value.flatMap(b=>b.items).filter(i=>
    (!category.value || category.value===i.category) &&
    [i.name,i.region,i.place].some(v=>v.toLowerCase().includes(q))
  ).sort((a,b)=>b.time.localeCompare(a.time))
})
const matches=computed(()=>keyword.value.trim()||category.value ? new Set(results.value.map(i=>i.regionId)) : null)
const visible=computed(()=>selected.value?results.value.filter(i=>i.regionId===selected.value.id):results.value)
const preview=computed(()=>hover.value||selected.value||blocks.value.find(b=>b.id===results.value[0]?.regionId))
async function refresh(){
  if(loading.value) return
  failure.value=''
  loading.value=true
  skipped.value=0
  try {
    const {items}=await fetchItems()
    const data=items.map(previewEdit)
    const areas=posts.value
    const uniqueArea={1:'library',2:'mei',4:'gym'}
    for(const item of data){
      const tag=item.description.match(/^【([^】]+)】/)
      const regionId=tag ? findPlace(tag[1])?.id : uniqueArea[item.locationId]
      const block=areas.find(b=>b.id===regionId)
      if(!block){ skipped.value++; continue }
      block.items.push({id:item.id,hasImage:item.hasImage,regionId:block.id,region:block.name,name:item.title,
        category:boardCategories[item.categoryId],status:states[item.status],
        place:item.description.slice(tag?.[0].length||0),time:item.eventDate,
        kind:item.kind==='LOST'?'寻物':'招领'})
    }
  } catch(e){failure.value=e.message}
  finally{loading.value=false}
}
watch(boardMode,()=>{
  keyword.value=category.value=''
  filter()
  if(boardMode.value){
    posts.value=createBlocks(false)
    refresh()
  }
},{immediate:true})
function resetList(){
  active.value=''
  if(list.value) list.value.scrollTop=0
}
function pick(b){
  selected.value=selected.value===b?null:b
  resetList()
}
function filter(){
  selected.value=null
  hover.value=null
  resetList()
}
function locate(item){
  active.value=item.id
  selected.value=blocks.value.find(b=>b.id===item.regionId)
  map.value.locate(selected.value)
  nextTick(()=>{
    const row=list.value.querySelector('.current')
    if(row) list.value.scrollTop+=row.getBoundingClientRect().top-list.value.getBoundingClientRect().top
  })
}
function publish(item){
  const block=examples.find(b=>b.id===item.regionId)
  block.items.unshift(item)
  keyword.value=''
  category.value=''
  locate(item)
}
</script>
<template>
  <div class="campus-page">
    <div class="top">
      <RouterLink to="/" class="brand"><MapPinCheck :size="26"/>寻迹 <small>FandIt</small></RouterLink>
      <span class="divider"></span><span>天津大学 · 北洋园校区</span>
      <Dropdown label="地图数据来源" :model-value="boardMode?'board':'examples'" @change="$router.replace($event==='board'?'/map?source=board':'/map')" :options="[{id:'board',name:'广场帖子'},{id:'examples',name:'地图示例 · 仅本页有效'}]"/>
      <RouterLink to="/">返回信息广场 ↗</RouterLink>
    </div>
    <div class="title-bar">
      <h1>校园失物招领地图</h1>
      <label class="lookup"><Search :size="19"/><input type="search" v-model="keyword" @input="filter" aria-label="搜索物品或地点" placeholder="搜索物品、建筑或具体地点"></label>
      <RouterLink v-if="boardMode" class="btn" :to="{path:'/publish',query:{region:selected?.id}}"><Plus :size="18"/>发布到广场</RouterLink>
      <button v-else class="btn" @click="modal.open(selected?.id,category)"><Plus :size="18"/>发布失物/招领</button>
    </div>
    <div class="filters">
      <button v-for="c in ['',...categories]" :key="c" :aria-pressed="category===c" @click="category=c;filter()">{{c||'全部'}}</button>
      <small>按住拖动 · 滚轮缩放 · 灰色数字为信息总数</small>
    </div>
    <div class="layout">
      <CampusMap ref="map" :blocks="blocks" :hover="hover" :matches="matches" :selected="selected?.id"
        @hover="hover=$event" @pick="pick"/>
      <aside>
        <RegionZoomPreview v-if="preview" :block="preview"/>
        <div class="list-title"><b>{{selected?.name||'全部区域'}}</b><small aria-live="polite">{{visible.length}} 条</small>
          <RouterLink v-if="selected && !boardMode" :to="{path:'/publish',query:{region:selected.id}}">在此发布到广场 ↗</RouterLink>
          <RouterLink v-if="active && boardMode" :to="'/items/'+active">查看详情 ↗</RouterLink>
          <button v-if="selected" aria-label="取消区域筛选" @click="pick(null)"><X :size="15"/></button>
        </div>
        <p v-if="boardMode && loading" role="status">正在加载广场帖子…</p>
        <p v-else-if="boardMode && failure" role="alert">{{failure}} <button @click="refresh">重试</button></p>
        <div v-else class="items" ref="list"><LostFoundList :items="visible" :active="active" @choose="locate"/></div>
      </aside>
    </div>
    <footer>地图来源 · 天津大学，天外天改图　/　{{boardMode?'当前广场记录中有 '+skipped+' 条缺少确定点位，请在广场查看':'模拟数据，仅本页有效'}}</footer>
    <PublishModal ref="modal" :blocks="blocks" @publish="publish"/>
  </div>
</template>
<style scoped>
.campus-page{max-width:1700px;margin:auto;padding:0 3%;color-scheme:light}
.top,.title-bar,.filters,.list-title{display:flex;align-items:center;gap:12px;flex-wrap:wrap}
.top{padding:17px 0;border-bottom:1px solid #dce7e2;font-size:14px;color:#53756b}
.brand{margin:0}
.top :deep(.dropdown button){padding:5px 8px;font-size:13px}
.divider{height:17px;background:#cfddd7;width:1px}
.top a:last-child,.filters small{margin-left:auto}
.title-bar{margin:25px 0 16px}
h1{margin:0 auto 0 0;font-size:clamp(22px,2.4vw,32px)}
.lookup{display:flex;align-items:center;gap:7px;background:white;border:1px solid #d9e4df;padding:0 13px;border-radius:10px;width:clamp(255px,30vw,450px);color:#52776c}
.lookup input{border:0;width:100%;padding:10px 0}
.filters{gap:6px;margin-bottom:18px}
.filters button{border-radius:20px;font-size:14px;padding:6px 17px}
.filters button[aria-pressed=true]{background:#126856;color:white;border-color:#126856}
.layout{display:grid;grid-template-columns:minmax(0,7fr) minmax(306px,3fr);gap:18px}
aside{background:white;border-radius:18px;border:1px solid #dfe8e5;box-shadow:0 4px 20px #21463e0c;display:flex;flex-direction:column;padding:12px 16px;min-height:0;height:calc(clamp(540px,68vh,820px) + 50px)}
.list-title{padding:12px 2px 8px;gap:8px}
.list-title button{margin-left:auto;display:grid;border:none;padding:5px}
.items{overflow:auto;scrollbar-width:thin}
footer{padding:18px 0}
@media(max-width:900px){
  .layout{grid-template-columns:100%}
  aside{height:auto}
  .items{max-height:480px}
  .lookup{order:3;width:100%}
  .filters small{width:100%}
  .top>span{display:none}
  .filters button{padding:6px 12px}
}
</style>
