<script setup>
import { ref, computed, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { Plus, Minus, Scan } from 'lucide-vue-next'
import { palette } from '../data/campusBlocks'
const props = defineProps({ blocks: Array, matches: Set, selected: String, hover: Object })
const emit = defineEmits(['hover', 'pick'])
const labels = computed(() => {
  const selected = props.blocks.find((b) => b.id === props.selected)
  const hover = props.hover
  return [selected?.id === hover?.id ? null : selected, hover].filter(Boolean)
})
const pane = ref()
const size = ref(1340)
const zoom = ref(1)
const tip = ref(null)
const latest = computed(() =>
  props.hover?.items.reduce((a, b) => (!a || a.time < b.time ? b : a), null)
)
const dim = (b) => !props.hover && !props.selected && props.matches && !props.matches.has(b.id)
const dragging = ref(false)
let start = null

function down(e) {
  if (e.button !== 0 || e.pointerType !== 'mouse') return
  const el = pane.value
  start = { x: e.clientX, y: e.clientY, left: el.scrollLeft, top: el.scrollTop }
}

function drag(e) {
  if (!start || !(e.buttons & 1)) return
  const el = pane.value,
    dx = e.clientX - start.x,
    dy = e.clientY - start.y
  if (!dragging.value) {
    if (Math.hypot(dx, dy) < 4) return
    dragging.value = true
    el.setPointerCapture(e.pointerId)
    leave()
  }
  el.scrollLeft = start.left - dx
  el.scrollTop = start.top - dy
}

function end() {
  start = null
  dragging.value = false
}

function wheel(e) {
  if (!e.deltaY) return
  leave()
  const el = pane.value,
    rect = el.getBoundingClientRect()
  const delta = e.deltaY * (e.deltaMode === 1 ? 16 : e.deltaMode === 2 ? el.clientHeight : 1)
  resize(
    zoom.value * Math.exp(-Math.max(-250, Math.min(delta, 250)) * 0.0018),
    false,
    e.clientX - rect.left,
    e.clientY - rect.top
  )
}

function move(e) {
  if (e.pointerType === 'touch' || dragging.value) return
  const x = e.clientX + 246 > window.innerWidth ? e.clientX - 238 : e.clientX + 16
  tip.value = {
    left: Math.max(6, x) + 'px',
    top: Math.max(6, Math.min(e.clientY + 16, window.innerHeight - 148)) + 'px',
  }
}

function enter(b, e) {
  if (e.pointerType === 'touch' || dragging.value) return
  emit('hover', b)
  move(e)
}

function leave() {
  emit('hover', null)
  tip.value = null
}

function center(x, y, behavior = 'instant') {
  const el = pane.value
  el.scrollTo({
    left: (x * size.value) / 1880 - el.clientWidth / 2,
    top: (y * size.value) / 1880 - el.clientHeight / 2,
    behavior,
  })
}

async function resize(factor = 1, reset = false, anchorX, anchorY) {
  const el = pane.value
  const u = anchorX ?? el.clientWidth / 2,
    v = anchorY ?? el.clientHeight / 2
  const x = (el.scrollLeft + u) / size.value,
    y = (el.scrollTop + v) / size.value
  const base = Math.max(1150, Math.min(el.clientWidth * 1.65, el.clientHeight * 1.84))
  zoom.value = Math.max(0.5, Math.min(4, factor))
  size.value = Math.max(el.clientWidth, base * zoom.value)
  await nextTick()
  if (reset) center(1170, 635)
  else el.scrollTo({ left: x * size.value - u, top: y * size.value - v, behavior: 'instant' })
}

async function locate(b) {
  leave()
  if (zoom.value < 1) await resize(1)
  center(b.labelX, b.labelY, 'smooth')
  pane.value.scrollIntoView({ block: 'nearest', behavior: 'smooth' })
}
defineExpose({ locate })
let observer
onMounted(() => {
  observer = new ResizeObserver(() => resize(zoom.value, true))
  observer.observe(pane.value)
})
onBeforeUnmount(() => observer.disconnect())
</script>
<template>
  <div class="map-shell">
    <div
      class="map-pane"
      ref="pane"
      :class="{ dragging }"
      @pointerleave="leave"
      @pointerdown="down"
      @pointermove="drag"
      @pointerup="end"
      @pointercancel="end"
      @lostpointercapture="end"
      @wheel.prevent="wheel"
      @dragstart.prevent
    >
      <svg
        :width="size"
        :height="(size * 1318) / 1880"
        viewBox="0 0 1880 1318"
        aria-label="北洋园校区互动地图"
        @click="emit('pick', null)"
      >
        <image href="/campus-base.svg" width="1880" height="1318" opacity="1" />
        <g
          v-for="b in blocks"
          :key="b.id"
          class="block"
          :class="{
            dim: dim(b),
            hot: hover === b,
            locked: selected === b.id,
            match: matches?.has(b.id),
          }"
        >
          <path class="shape" fill-rule="evenodd" :d="b.path" :fill="b.color" />
          <g v-if="b.items.length" :transform="'translate(' + b.badgeX + ' ' + b.badgeY + ')'">
            <circle r="12" fill="#606970" stroke="white" stroke-width="2" />
            <text class="count">{{ b.items.length }}</text>
          </g>
        </g>
        <!-- Stable hit targets prevent the animated shapes from stealing pointer events. -->
        <path
          v-for="b in blocks"
          :key="b.id"
          :d="b.hitPath"
          fill-rule="evenodd"
          class="target"
          role="button"
          tabindex="0"
          :aria-label="b.name"
          :aria-pressed="selected === b.id"
          @pointerenter="enter(b, $event)"
          @pointermove="move"
          @pointerleave="leave"
          @click.stop="emit('pick', b)"
          @keydown.enter.prevent="emit('pick', b)"
          @keydown.space.prevent="emit('pick', b)"
        />
        <!-- SVG paints in document order. Keep the hovered name above all other layers. -->
        <g class="labels" pointer-events="none" aria-hidden="true">
          <text
            v-for="b in labels"
            :key="b.id"
            :x="b.labelX"
            :y="b.labelY"
            class="label"
            :class="{ vertical: b.id === 'gym' }"
          >
            {{ b.name }}
          </text>
        </g>
      </svg>
    </div>
    <div class="tools">
      <button aria-label="放大地图" :disabled="zoom >= 4" @click="resize(zoom + 0.5)">
        <Plus :size="18" />
      </button>
      <button aria-label="缩小地图" :disabled="zoom <= 0.5" @click="resize(zoom - 0.5)">
        <Minus :size="18" />
      </button>
      <button aria-label="地图复位" @click="resize(1, true)"><Scan :size="18" /></button>
    </div>
    <div class="legend">
      <span v-for="(color, type) in palette" :key="type"
        ><i :style="{ background: color }"></i>{{ type }}</span
      >
    </div>
    <Teleport to="body">
      <div v-if="hover && tip" class="map-tip" :style="tip">
        <b>{{ hover.name }}</b>
        <div>寻找中 {{ hover.lostCount }}　已归还 {{ hover.foundCount }}</div>
        <div v-if="latest" class="latest">最新 · {{ latest.kind }} · {{ latest.name }}</div>
        <div v-else class="latest">暂无失物招领信息</div>
      </div>
    </Teleport>
  </div>
</template>
<style scoped>
.map-shell {
  position: relative;
  overflow: hidden;
  border-radius: 18px;
  background: white;
  box-shadow: 0 4px 20px #21463e0c;
  border: 1px solid #dfe8e5;
}
.map-pane {
  height: clamp(540px, 68vh, 820px);
  overflow: auto;
  background: #f6faf6;
  overscroll-behavior: contain;
  scrollbar-width: thin;
}
.map-pane svg {
  display: block;
  margin: auto;
}
.block {
  pointer-events: none;
  transition: opacity 0.25s ease;
}
.block.dim {
  opacity: 0.35;
}
.map-pane {
  cursor: grab;
  user-select: none;
}
.map-pane.dragging,
.dragging .target {
  cursor: grabbing;
}
.shape {
  transform-box: fill-box;
  transform-origin: center;
  transition: transform 0.25s ease;
}

.hot .shape {
  transform: scale(1.12);
}
.target {
  cursor: pointer;
  fill: transparent;
}
.target:focus {
  outline: none;
}
.target:focus-visible:not([aria-pressed='true']) {
  stroke: #126957;
  stroke-width: 2px;
  stroke-dasharray: 4 3;
}
text {
  text-anchor: middle;
  dominant-baseline: central;
  pointer-events: none;
  font-weight: 700;
}
.label {
  font-size: 17px;
  fill: #142f2b;
  paint-order: stroke;
  stroke: #fffc;
  stroke-width: 4px;
  stroke-linejoin: round;
}
.vertical {
  writing-mode: vertical-rl;
  font-size: 15px;
}
.count {
  font-size: 15px;
  fill: white;
}
.tools {
  position: absolute;
  left: 14px;
  top: 14px;
  display: grid;
  gap: 5px;
  box-shadow: 0 2px 12px #073d2314;
}
.tools button {
  display: grid;
  place-items: center;
  padding: 10px;
}
.legend,
.legend span {
  display: flex;
  align-items: center;
  gap: 6px;
}
.legend {
  padding: 13px 18px;
  gap: 9px 17px;
  flex-wrap: wrap;
  color: #4c655e;
  font-size: 13px;
}
.legend i {
  width: 13px;
  height: 13px;
  border-radius: 4px;
  border: 1px solid #15372621;
}
.map-tip {
  position: fixed;
  pointer-events: none;
  z-index: 50;
  width: 222px;
  background: #103d36;
  color: white;
  box-shadow: 0 6px 22px #143c3233;
  padding: 14px 16px;
  border-radius: 13px;
  font-size: 13px;
}
.map-tip b {
  font-size: 16px;
}
.latest {
  border-top: 1px solid #ffffff42;
  margin-top: 8px;
  padding-top: 8px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
@media (max-width: 800px) {
  .map-pane {
    height: 55vh;
    min-height: 360px;
  }
}
</style>
