<script setup>
import { computed, reactive, ref, watch, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api, actor } from '../../api'
import { categories, names } from '../../catalog'
import { buildings } from '../../campus'
import { campusBlocks } from '../../data/campusBlocks'
import CampusPicker from '../../components/CampusPicker.vue'
import PhotoPreview from '../../components/PhotoPreview.vue'

const router=useRouter(), route=useRoute()
const key='fandit:draft:'+actor.value
const today=new Date().toLocaleDateString('sv-SE')
const blank={kind:'LOST',title:'',categoryId:1,locationId:1,color:'',eventDate:today,description:'',building:''}
const draft=reactive({...blank})
const busy=ref(false), error=ref(''), notice=ref(''), photoKey=ref(0)
const region=campusBlocks.find(b=>b.id===route.query.region)
try {
  const saved=JSON.parse(sessionStorage.getItem(key))
  if(saved && typeof saved.description==='string'){
    for(const field of Object.keys(blank)){
      if(typeof saved[field]===typeof blank[field]) draft[field]=saved[field]
    }
    notice.value='已恢复本次会话的草稿'
  }
} catch {notice.value='无法读取草稿，仍可正常发布'}
const prefix=computed(()=>draft.building?'【'+draft.building+'】':'')
const remaining=computed(()=>300-prefix.value.length)
watch(draft,()=>{
  try {
    sessionStorage.setItem(key,JSON.stringify(draft))
    notice.value='文字草稿已保存到当前标签页'
  } catch {notice.value='草稿未保存，请勿关闭页面'}
},{flush:'sync'})
if(region){
  const point=buildings.find(p=>p.name.replace(/（.*食堂）$/,'食堂')===region.name)
  draft.locationId=point?.locationId || (region.type==='教学楼'?3:6)
  draft.building=region.name
  router.replace('/publish')
}
function reset(){
  if(!window.confirm('清空当前身份的文字草稿和预览图片？')) return
  Object.assign(draft,blank)
  photoKey.value++
  sessionStorage.removeItem(key)
  error.value=notice.value=''
}
let alive=true
onBeforeUnmount(()=>{alive=false})
async function submit() {
  if(busy.value) return
  error.value=''
  if(!draft.title || !draft.color || !draft.description){
    error.value='标题、颜色和公开描述不能只填写空格。'
    return
  }
  if(draft.description.length>remaining.value){
    error.value='公开描述过长，请缩短后再发布。'
    return
  }
  busy.value=true
  try {
    const {kind,title,categoryId,locationId,color,eventDate,description}=draft
    const item=await api.post('/items',{kind,title,categoryId,locationId,color,eventDate,description:prefix.value+description})
    sessionStorage.removeItem(key)
    if(alive) await router.replace('/items/'+item.id)
  } catch(e) {error.value=e.message}
  finally {busy.value=false}
}
</script>
<template>
  <form class="panel stack" @submit.prevent="submit">
    <RouterLink to="/">← 信息广场</RouterLink>
    <div><h2>发布一条信息</h2><small>发布人 · {{names[actor]}}　{{notice}}</small></div>
    <fieldset class="stack" :disabled="busy">
      <div class="pair">
        <label>类型<select v-model="draft.kind"><option value="LOST">寻物</option><option value="FOUND">招领</option></select></label>
        <label>类别<select v-model="draft.categoryId"><option v-for="(v,i) in categories.slice(1)" :key="v" :value="i+1">{{v}}</option></select></label>
      </div>
      <label>物品标题<input required v-model.trim="draft.title" maxlength="60" placeholder="如 白色蓝牙耳机"></label>
      <PhotoPreview :key="photoKey" @suggest="draft.color=$event"/>
      <div class="pair">
        <label>颜色<input required v-model.trim="draft.color" maxlength="20" placeholder="如 白色"></label>
        <label>丢失或拾取日期<input required type="date" v-model="draft.eventDate" :max="today"></label>
      </div>
      <CampusPicker v-model="draft.locationId" v-model:building="draft.building"/>
      <label>公开描述<textarea required v-model.trim="draft.description" :maxlength="remaining" placeholder="补充具体位置和外观，保留一处特征供核对。请勿填写联系方式或证件号。"></textarea></label>
      <small>{{draft.description.length}} / {{remaining}} 字 · 公开内容请勿包含个人隐私</small>
    </fieldset>
    <p role="alert" v-if="error">{{error}}</p>
    <div class="row">
      <button type="button" :disabled="busy" @click="reset">清空草稿</button>
      <button class="btn" :disabled="busy">{{busy?'正在发布…':'发布并查看匹配'}}</button>
    </div>
  </form>
</template>
<style scoped>
fieldset{min-width:0;border:none;margin:0;padding:0}
.pair{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:14px}
.btn{flex:1}
@media(max-width:480px){.pair{grid-template-columns:minmax(0,1fr)}}
</style>
