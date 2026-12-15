<script setup>
import { computed, ref, nextTick } from 'vue'
import { MapPinned, Minus, Plus, X } from 'lucide-vue-next'
import { locations } from '../catalog'
import { buildings, crop } from '../campus'

import { campusBlocks } from '../data/campusBlocks'
const locationId = defineModel({ type: Number, required: true })
const building = defineModel('building',{type:String,default:''})
const selected = computed(()=>buildings.find(b=>b.name===building.value))
const dialog = ref(), viewport = ref()
const focus = ref(null), loaded = ref(false), failed = ref(false)
const scale = ref(1)
const scaleX = 9728/3264, scaleY = 9185/3081
const percent = n => (100 * n / crop.size) + '%'
function position(p) {
  return { left: percent(p.x - crop.x), top: percent(p.y * scaleY / scaleX - crop.y),
    width: percent(p.width), height: percent(p.height * scaleY / scaleX) }
}

function select(point) {
  building.value = point.name
  locationId.value = point.locationId
  dialog.value.close()
}
function center(x, y) {
  const el = viewport.value
  el.scrollLeft = x * el.scrollWidth - el.clientWidth / 2
  el.scrollTop = y * el.scrollHeight - el.clientHeight / 2
}
async function open() {
  focus.value = selected.value
  dialog.value.querySelector("select").value = ""
  loaded.value = true
  dialog.value.showModal()
  scale.value = 1
  await nextTick()
  const p = selected.value
  center(p ? (p.x-crop.x)/crop.size : 0.5, p ? (p.y*scaleY/scaleX-crop.y)/crop.size : 0.5)
}
async function zoom(delta) {
  const el = viewport.value
  const x = (el.scrollLeft + el.clientWidth / 2) / el.scrollWidth
  const y = (el.scrollTop + el.clientHeight / 2) / el.scrollHeight
  scale.value += delta
  await nextTick()
  center(x, y)
}
</script>

<template>
  <div class="picker">
    <label for="item-area">地点</label>
    <div class="row">
      <select id="item-area" v-model="locationId" @change="building=''">
        <option v-for="(v,i) in locations.slice(1)" :key="v" :value="i+1">{{v}}</option>
      </select>
      <button type="button" class="launch" @click="open"><MapPinned :size="18"/>地图选点</button>
    </div>
    <small v-if="building" role="status">{{building}} · 发布时将地点写入公开描述，归入「{{locations[locationId]}}」</small>
    <Teleport to="body">
      <dialog ref="dialog" aria-label="校园地图选点">
        <div class="row controls">
          <b>北洋园校区</b>
          <button type="button" aria-label="缩小" :disabled="scale===1" @click="zoom(-1)"><Minus/></button>
          <button type="button" aria-label="放大" :disabled="scale===3" @click="zoom(1)"><Plus/></button>
          <button type="button" aria-label="关闭" @click="dialog.close()"><X/></button>
        </div>
        <select aria-label="按建筑名称选点" value="" @change="select(buildings[$event.target.value])">
          <option value="" disabled>按建筑名称选点</option>
          <option v-for="(p,i) in buildings" :value="i" :key="p.name">{{p.name}} · {{locations[p.locationId]}}</option>
        </select>
        <p aria-live="polite">{{focus ? focus.name+' → '+locations[focus.locationId] : '点击建筑或标记选点，可放大后滚动查看'}}</p>
        <div ref="viewport" class="viewport">
          <div v-if="failed" class="error">地图加载失败，请使用上方建筑列表。</div>
          <div v-else-if="loaded" class="map" :style="{width:scale*100+'%'}">
            <div class="base"
              :style="{width:percent(1880*4/scaleX),height:percent(1318*4/scaleX),left:percent(1060/scaleX-crop.x),top:percent(748/scaleX-crop.y)}">
              <svg viewBox="0 0 1880 1318" aria-hidden="true">
                <image href="/campus-base.svg" width="1880" height="1318" @error="failed=true"/>
                <path v-for="b in campusBlocks" :key="b.id" :d="b.path" fill-rule="evenodd" :fill="b.color"/>
              </svg>
            </div>
            <button v-for="p in buildings" :key="p.name" type="button" :aria-label="p.name"
              :title="p.name" :aria-pressed="selected?.name===p.name" :style="position(p)"
              @mouseenter="focus=p" @focus="focus=p" @click="select(p)"/>
          </div>
        </div>
        <small>图源 天津大学 · 改图 天外天 · 2026 年 8 月</small>
      </dialog>
    </Teleport>
  </div>
</template>

<style scoped>
.picker {display:grid;gap:5px}
select {flex:1;width:100%}
.launch,.controls button {display:flex;align-items:center;gap:6px;color:#116959;background:#eff7f4}
dialog {color-scheme:light;color:#183d37;background:white;width:min(96vw, max(420px, 96dvh - 170px), 890px);max-width:none;max-height:96dvh;padding:16px;border:0;border-radius:18px}
dialog::backdrop {background:#102a2680}
.controls {margin-bottom:10px}
.controls b {margin-right:auto}
.controls button {padding:8px}
dialog p {margin:6px 0;font-size:14px}
.viewport {overflow:auto;max-height:calc(96dvh - 202px);border-radius:10px;overscroll-behavior:contain}
.map {aspect-ratio:1;position:relative;overflow:hidden;background:#edf6ef}
.base {position:absolute;pointer-events:none}
.base svg {position:absolute;inset:0;width:100%;height:100%;user-select:none}
.map button {position:absolute;transform:translate(-50%,-50%);padding:0;border:none;background:transparent;display:grid;place-items:center}
.map button::after {content:'';position:absolute;left:0;top:0;transform:translate(-30%,-30%);width:clamp(4px,.55vw,7px);aspect-ratio:1;background:#006350;border:1.5px solid white;border-radius:50%;box-shadow:0 1px 4px #153a36aa}
.map button:is(:hover,:focus-visible,[aria-pressed=true]) {outline:none;z-index:1}
.map button:is(:hover,:focus-visible,[aria-pressed=true])::after {background:#ed6618}
.error {padding:20px}
</style>
