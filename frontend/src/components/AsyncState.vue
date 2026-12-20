<script setup>
import { PackageOpen, CircleAlert } from 'lucide-vue-next'
defineProps({ loading: Boolean, error: String, empty: String, count: { type: Number, default: 3 } })
defineEmits(['retry'])
</script>
<template>
  <div v-if="loading" class="grid" role="status" aria-label="正在加载">
    <div v-for="i in count" :key="i" class="skeleton"></div>
  </div>
  <div v-else-if="error" role="alert" class="note row">
    <CircleAlert :size="18" />{{ error }}<button @click="$emit('retry')">重试</button>
  </div>
  <section v-else-if="empty" class="empty">
    <PackageOpen :size="36" />
    <h3>{{ empty }}</h3>
    <slot />
  </section>
</template>
<style scoped>
.skeleton {
  min-height: 130px;
  border-radius: 16px;
  background: linear-gradient(105deg, #e6efeb 30%, #f7fcfa 50%, #e6efeb 70%);
  background-size: 250% 100%;
  animation: load 1.4s infinite;
}
@keyframes load {
  to {
    background-position: -160% 0;
  }
}
@media (prefers-reduced-motion: reduce) {
  .skeleton {
    animation: none;
  }
}
.row {
  flex-wrap: wrap;
}
</style>
