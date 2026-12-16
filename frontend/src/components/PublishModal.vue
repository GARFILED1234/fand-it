<script setup>
import Dropdown from '../components/Dropdown.vue'
import { reactive, ref } from 'vue'
import { categories } from '../data/lostItems'
import { X } from 'lucide-vue-next'
const props=defineProps({blocks:Array})
const emit=defineEmits(['publish'])
const modal=ref()
const latest=ref('')
const draft=reactive({})
function open(regionId,category){
  const now=new Date()
  Object.assign(draft,{kind:'失物',name:'',category:category||categories[0],regionId:regionId||'',place:'',
    time:new Date(now-now.getTimezoneOffset()*60000).toISOString().slice(0,16),contact:'',status:'寻找中'})
  latest.value=draft.time
  modal.value.showModal()
}
defineExpose({open})
function submit(){
  const block=props.blocks.find(b=>b.id===draft.regionId)
  if(!block || !draft.name || !draft.place || !draft.contact) return
  emit('publish',{...draft,id:crypto.randomUUID(),region:block.name})
  modal.value.close()
}
</script>
<template>
  <dialog ref="modal" aria-label="发布失物或招领">
    <form @submit.prevent="submit">
      <div class="wide row"><h2>发布失物 / 招领</h2><button type="button" aria-label="关闭" @click="modal.close()"><X :size="17"/></button></div>
      <label>类型<Dropdown label="类型" v-model="draft.kind" :options="['失物','招领']"/></label>
      <label>物品类别<Dropdown label="物品类别" v-model="draft.category" :options="categories"/></label>
      <label class="wide">物品名称<input required maxlength="40" v-model.trim="draft.name" placeholder="例如 白色无线耳机"></label>
      <label>地图区域<Dropdown label="地图区域" v-model="draft.regionId" placeholder="选择区域" :options="blocks"/></label>
      <label>具体地点<input required maxlength="50" v-model.trim="draft.place" placeholder="如 三层阅览室"></label>
      <label>时间<input required type="datetime-local" :max="latest" v-model="draft.time"></label>
      <label>状态<Dropdown label="状态" v-model="draft.status" :options="['寻找中','已归还']"/></label>
      <label class="wide">联系方式<input required v-model.trim="draft.contact" maxlength="60" placeholder="仅填虚构站内号"></label>
      <small class="wide">地图演示数据仅在当前页面有效。请勿填写真实联系方式。</small>
      <button class="btn wide" :disabled="!draft.regionId || !draft.name || !draft.place || !draft.contact">确认发布</button>
    </form>
  </dialog>
</template>
<style scoped>
dialog{width:min(92vw,580px);border:none;border-radius:20px;padding:24px;color:#183d37;background:white}
dialog::backdrop{background:#092d2766}
form{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:14px}
.row{justify-content:space-between}
h2{margin:0;font-size:20px}
.wide{grid-column:1/-1}
@media(max-width:560px){form{grid-template-columns:minmax(0,1fr)}}
</style>
