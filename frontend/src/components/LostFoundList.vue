<script setup>
import ExamplePhoto from './ExamplePhoto.vue'
import { Shirt, Headphones, Umbrella, BookOpen, MapPin, Package } from 'lucide-vue-next'
defineProps({ items: Array, active: [String, Number] })
defineEmits(['choose'])
const icons = { 数码产品: Headphones, 生活用品: Umbrella, 书籍文具: BookOpen, 衣物配饰: Shirt }
</script>
<template>
  <div class="feed">
    <p v-if="!items.length">未找到相关信息，请换个关键词或取消筛选。</p>
    <button
      v-for="i in items"
      :key="i.id"
      :class="{ current: active === i.id }"
      @click="$emit('choose', i)"
    >
      <ExamplePhoto :item="i">
        <span class="symbol"><component :is="icons[i.category] || Package" :size="19" /></span>
      </ExamplePhoto>
      <span class="info">
        <span
          ><strong>{{ i.name }}</strong>
          <em :class="{ back: i.status === '已归还' }">{{ i.status }}</em></span
        >
        <small><MapPin :size="12" /> {{ i.region }} · {{ i.place }}</small>
        <small>{{ i.kind }} · {{ i.category }} · {{ i.time.replace('T', ' ') }}</small>
      </span>
    </button>
  </div>
</template>
<style scoped>
.feed {
  min-height: 0;
  overflow: auto;
  scrollbar-width: thin;
}
button {
  display: flex;
  gap: 10px;
  text-align: left;
  width: 100%;
  border: 0;
  border-bottom: 1px solid #edf1ef;
  border-radius: 0;
  padding: 14px 6px;
}
button:hover,
.current {
  background: #f1faf6;
  border-radius: 10px;
}
.symbol {
  background: #e1f3ed;
  border-radius: 12px;
  width: 36px;
  height: 36px;
  flex: none;
  display: grid;
  place-items: center;
  color: #146d58;
}
.info {
  display: grid;
  gap: 3px;
  flex: 1;
  overflow-wrap: anywhere;
}
em {
  display: inline-block;
  font: 12px/1.7 sans-serif;
  color: #a34a1a;
  background: #fff1e4;
  padding: 0 6px;
  border-radius: 5px;
}
.back {
  color: #186551;
  background: #dcf4ea;
}
</style>
