<script setup>
import { computed } from 'vue'
const props = defineProps({ block: Object })
const view = computed(() => {
  const { x, y, w, h } = props.block.bounds
  const side = Math.max(w, h) * 1.48
  return [x + w / 2 - side / 2, y + h / 2 - side / 2, side, side].join(' ')
})
</script>
<template>
  <section class="preview">
    <svg width="260" height="260" :viewBox="view" :aria-label="block.name + '局部放大'">
      <path :d="block.path" fill-rule="evenodd" :fill="block.color" />
    </svg>
    <div class="caption">
      <b>{{ block.name }}</b
      ><span>{{ block.items.length }} 条信息</span>
    </div>
    <small>{{ block.type }}　·　寻找中 {{ block.lostCount }}　已归还 {{ block.foundCount }}</small>
  </section>
</template>
<style scoped>
.preview {
  text-align: center;
  padding: 0 0 12px;
  border-bottom: 1px solid #e1ebe7;
}
svg {
  display: block;
  margin: auto;
  max-width: 100%;
  background: radial-gradient(#dce8e3 1px, transparent 1px) 0 0 / 14px 14px;
}
.caption {
  display: flex;
  justify-content: center;
  align-items: center;
  gap: 10px;
  font-size: 17px;
}
span {
  font-size: 13px;
  color: #126952;
}
</style>
