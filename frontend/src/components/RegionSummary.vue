<script setup>
defineProps({ block: { type: Object, required: true } })
</script>
<template>
  <section class="region-summary" aria-label="区域概况">
    <div class="caption">
      <b>{{ block.name }}</b
      ><span>{{ block.items.length }} 条信息</span>
    </div>
    <small>{{ block.type }}　·　寻找中 {{ block.lostCount }}　已归还 {{ block.foundCount }}</small>
  </section>
</template>
<style scoped>
.region-summary {
  text-align: center;
  padding: 0 0 12px;
  border-bottom: 1px solid #e1ebe7;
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
