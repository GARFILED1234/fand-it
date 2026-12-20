<script setup>
import { ref } from 'vue'
const box = ref()
const text = ref('')
const action = ref('')
let resolve

function ask(message, label = '确认') {
  text.value = message
  action.value = label
  box.value.showModal()
  return new Promise((done) => {
    resolve = done
  })
}
defineExpose({ ask })
</script>
<template>
  <dialog
    ref="box"
    aria-label="确认操作"
    @close="resolve?.(box.returnValue === 'yes')"
    @cancel.prevent="box.close('no')"
  >
    <form method="dialog" class="stack">
      <b>{{ text }}</b>
      <div class="row">
        <button value="no" autofocus>取消</button
        ><button class="btn" value="yes">{{ action }}</button>
      </div>
    </form>
  </dialog>
</template>
<style scoped>
dialog {
  border: none;
  border-radius: 18px;
  padding: 26px;
  width: min(390px, 92vw);
  color: inherit;
}
dialog::backdrop {
  background: #15363166;
}
.row {
  justify-content: flex-end;
  margin-top: 10px;
}
</style>
