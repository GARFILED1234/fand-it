<script setup>
import { computed, ref } from 'vue'

const props = defineProps({ item: Object })
// The sprite is ordered by row, four square photos per row.
const names = [
  '蓝色校园卡',
  '白色学生证',
  '黑色证件套',
  '白色蓝牙耳机',
  '银色充电宝',
  '黑色 U 盘',
  '小熊挂件钥匙',
  '一串宿舍钥匙',
  '自行车钥匙',
  '海蓝色折叠伞',
  '透明长柄伞',
  '米色遮阳伞',
  '高等数学笔记',
  '线性代数教材',
  '英语词汇手册',
  '深绿帆布包',
  '白色耳机盒',
  '银色保温杯',
  '白色无线耳机',
  '蓝色折叠伞',
]
const failed = ref(false)
const index = computed(() => {
  const { id, title, name, example } = props.item
  if (!example && !(Number.isInteger(id) && id >= 1 && id <= 6)) return -1
  return names.indexOf(title || name)
})
</script>
<template>
  <img
    v-if="item.hasImage && !failed"
    :src="'/api/items/' + item.id + '/image'"
    :alt="item.title"
    loading="lazy"
    class="uploaded"
    @error="failed = true"
  />
  <span
    v-else-if="index >= 0"
    class="example-photo"
    role="img"
    :aria-label="names[index] + '（AI 生成示例图）'"
  >
    <img
      src="/lost-photos.png"
      alt=""
      :style="{ left: -(index % 4) * 103 + '%', top: -Math.floor(index / 4) * 103 + '%' }"
    />
  </span>
  <slot v-else />
</template>
<style scoped>
.uploaded {
  width: var(--photo-size, 68px);
  aspect-ratio: 1;
  object-fit: cover;
  border-radius: 12px;
  flex: none;
}
.example-photo {
  display: block;
  position: relative;
  flex: none;
  width: var(--photo-size, 68px);
  aspect-ratio: 1;
  overflow: hidden;
  border-radius: 12px;
  background: #eef3ef;
}
.example-photo img {
  position: absolute;
  max-width: none;
  clip-path: inset(0);
  margin: -1.5%;
  width: 412%;
  height: 515%;
}
</style>
