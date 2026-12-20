<script setup>
import { computed, nextTick, ref, watch, useId } from 'vue'
import { ChevronDown } from 'lucide-vue-next'
const props = defineProps({
  label: String,
  options: Array,
  groups: Array,
  placeholder: String,
  disabled: Boolean,
  inputId: String,
})
const value = defineModel()
const emit = defineEmits(['change'])
const uid = useId()
const groups = computed(
  () =>
    props.groups || [
      {
        group: '',
        points: props.options.map((p) => (typeof p === 'string' ? { id: p, name: p } : p)),
      },
    ]
)
const options = computed(() => groups.value.flatMap((g) => g.points))
const current = computed(() => options.value.find((p) => p.id === value.value))
const root = ref()
const menu = ref()
const expanded = ref(false)
const active = ref(0)
const layout = ref({})

function position() {
  const rect = root.value.getBoundingClientRect()
  const view = window.visualViewport
  const top = view?.offsetTop ?? 0
  const bottom = top + (view?.height ?? window.innerHeight)
  const left = view?.offsetLeft ?? 0
  const right = left + (view?.width ?? document.documentElement.clientWidth)
  const box = root.value.closest('dialog,.panel')?.getBoundingClientRect()
  const low = Math.max(top, box?.top ?? top) + 10,
    high = Math.min(bottom, box?.bottom ?? bottom) - 10
  const up = rect.top - low - 6,
    down = high - rect.bottom - 6
  const above = down < Math.min(300, options.value.length * 40 + 8) && up > down
  const height = Math.floor(Math.min(300, Math.max(up, down)))
  if (rect.bottom <= low || rect.top >= high || height < 40) {
    expanded.value = false
    return
  }
  const min = Math.max(left, box?.left ?? left) + 8,
    max = Math.min(right, box?.right ?? right) - 8
  const width = Math.min(max - min, Math.max(rect.width, 130))
  layout.value = {
    width: width + 'px',
    left: Math.max(min, Math.min(rect.left, max - width)) + 'px',
    maxHeight: height + 'px',
    top: (above ? rect.top - 6 : rect.bottom + 6) + 'px',
    transform: above ? 'translateY(-100%)' : 'none',
  }
}

function outside(event) {
  if (!root.value.contains(event.target)) expanded.value = false
}
watch(expanded, (open, _, cleanup) => {
  if (!open) return
  const controller = new AbortController()
  const config = { signal: controller.signal, passive: true }
  window.addEventListener('pointerdown', outside, config)
  window.addEventListener('resize', position, config)
  window.addEventListener(
    'scroll',
    (e) => {
      if (e.target !== menu.value) position()
    },
    { ...config, capture: true }
  )
  root.value.closest('dialog')?.addEventListener('close', () => (expanded.value = false), config)
  window.visualViewport?.addEventListener('resize', position, config)
  window.visualViewport?.addEventListener('scroll', position, config)
  cleanup(() => controller.abort())
})

async function highlight(index) {
  active.value = Math.max(0, Math.min(index, options.value.length - 1))
  await nextTick()
  if (menu.value?.showPopover && !menu.value.matches(':popover-open')) menu.value.showPopover()
  const row = menu.value?.querySelector('.highlight')
  if (!row) return
  const list = menu.value
  if (row.offsetTop < list.scrollTop) list.scrollTop = row.offsetTop
  else if (row.offsetTop + row.offsetHeight > list.scrollTop + list.clientHeight)
    list.scrollTop = row.offsetTop + row.offsetHeight - list.clientHeight
}

function toggle() {
  expanded.value = !expanded.value
  if (expanded.value) {
    position()
    highlight(options.value.indexOf(current.value))
  }
}

function choose(point) {
  value.value = point.id
  emit('change', point.id)
  expanded.value = false
}

function keydown(event) {
  const key = event.key
  if (key === 'Escape' || key === 'Tab') {
    if (key === 'Escape' && expanded.value) event.preventDefault()
    expanded.value = false
    return
  }
  if (!['ArrowDown', 'ArrowUp', 'Home', 'End', 'Enter', ' '].includes(key)) return
  event.preventDefault()
  if (!expanded.value) return toggle()
  if (key === 'Enter' || key === ' ') return choose(options.value[active.value])
  if (key === 'Home' || key === 'End')
    return highlight(key === 'Home' ? 0 : options.value.length - 1)
  highlight(active.value + (key === 'ArrowDown' ? 1 : -1))
}
</script>

<template>
  <div ref="root" class="dropdown">
    <button
      type="button"
      :id="inputId"
      role="combobox"
      :aria-controls="uid"
      :disabled="disabled"
      :aria-label="label"
      :aria-expanded="expanded"
      :aria-activedescendant="expanded ? uid + '-' + options[active]?.id : undefined"
      @click="toggle"
      @keydown="keydown"
      @blur="expanded = false"
    >
      <span>{{ current?.name ?? placeholder }}</span
      ><ChevronDown :size="16" />
    </button>
    <div
      v-if="expanded"
      ref="menu"
      :id="uid"
      role="listbox"
      :aria-label="label + '选项'"
      popover="manual"
      :style="layout"
      @mousedown.prevent
      @click.prevent.stop
    >
      <div v-for="g in groups" :key="g.group" role="group" :aria-label="g.group">
        <strong v-if="g.group">{{ g.group }}</strong>
        <div
          v-for="p in g.points"
          :key="p.id"
          role="option"
          :id="uid + '-' + p.id"
          :aria-selected="p.id === value"
          :class="{ highlight: options[active] === p }"
          @click="choose(p)"
        >
          {{ p.name }}
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.dropdown {
  min-width: 0;
}
button {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  width: 100%;
  text-align: left;
}
button span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
svg {
  flex: none;
}
[role='listbox'] {
  position: fixed;
  z-index: 1000;
  inset: auto;
  margin: 0;
  padding: 0;
  color: #183d37;
  font-size: 14px;
  font-weight: 400;
  text-align: left;
  overflow-y: auto;
  overscroll-behavior: contain;
  scrollbar-width: thin;
  border: 1px solid #c5dad2;
  background: white;
  border-radius: 12px;
  box-shadow: 0 5px 18px #143c3220;
  overflow-wrap: anywhere;
}
strong {
  display: block;
  background: #f4f8f6;
  color: #52746a;
  font-size: 12px;
  padding: 6px 12px;
}
[role='option'] {
  padding: 8px 12px;
  cursor: pointer;
}
[role='option']:hover,
.highlight {
  background: #e6f4ef;
}
[aria-selected='true'] {
  font-weight: bold;
  color: #096654;
}
</style>
