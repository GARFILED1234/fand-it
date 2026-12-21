<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { api, actor, authOpen } from '../../api'
import { names, locations, categories, states, actions } from '../../catalog'
const path = '/items/'+useRoute().params.id
const item = ref(), claim = ref(), matches = ref([]), proof = ref(''), error = ref(''), busy = ref(false)
const allowed = computed(() => actor.value && item.value ? actions(item.value,actor.value,claim.value) : [])
const labels = {APPLY:'提交认领申请',APPROVE:'通过',REJECT:'驳回',RETURN:'确认已线下归还'}
async function load() {
  error.value = ''
  try {
    const data = await Promise.all([api.get(path),api.get(path+'/matches'),actor.value ? api.get(path+'/claim') : null])
    ;[item.value,matches.value,claim.value] = data
  } catch(e) { error.value = e.message }
}
async function act(action) {
  busy.value = true
  try {
    await api.post(path+'/claim',{action,proof:proof.value,claimId:claim.value?.id})
    proof.value = ''
    await load()
  } catch(e) { error.value = e.message }
  finally { busy.value = false }
}
onMounted(load)
</script>
<template>
  <section class="panel stack">
    <RouterLink to="/">← 信息广场</RouterLink>
    <p v-if="error" role="alert">{{error}} <button @click="load">刷新</button></p>
    <template v-if="item">
      <div><strong :class="item.kind">{{item.kind==='FOUND'?'招领':'寻物'}} · {{states[item.status]}}</strong>　{{names[item.ownerId] || '用户 #'+item.ownerId}} 发布</div>
      <h2>{{item.title}}</h2>
      <small>{{categories[item.categoryId]}}　/　{{item.color}}　/　{{locations[item.locationId]}}　/　{{item.eventDate}}</small>
      <img v-if="item.hasImage" class="photo" :src="'/api'+path+'/image'" :alt="item.title"
        @error="item.hasImage=false">
      <p>{{item.description}}</p>
      <p class="note" v-if="claim">申请人 {{names[claim.applicantId] || '用户 #'+claim.applicantId}} · 特征证明　{{claim.proof}}</p>
      <button v-if="!actor && item.kind==='FOUND' && item.status==='OPEN'" class="btn" @click="authOpen=true">登录后认领</button>
      <label v-if="allowed.includes('APPLY')">认领证明<textarea v-model.trim="proof" maxlength="300" placeholder="请用虚构特征说明物品归属"></textarea></label>
      <div v-if="allowed.length" class="row">
        <button v-for="key in allowed" :key="key" :class="{btn:key!=='REJECT'}"
          :disabled="busy || (key==='APPLY' && !proof)" @click="act(key)">{{labels[key]}}</button>
      </div>
      <template v-if="item.status==='OPEN'">
        <h3>可能匹配的物品</h3>
        <small>按类别、颜色、地点和日期评分，分数仅供核对。</small>
        <p v-if="!matches.length">暂时没有候选物品。</p>
        <RouterLink class="note" v-for="m in matches" :to="'/items/'+m.item.id" :key="m.item.id">
          <b>{{m.item.title}}　{{m.score}} 分 ↗</b><br><small>{{m.reasons.join('　')}}</small>
        </RouterLink>
      </template>
    </template>
  </section>
</template>
<style scoped>
.photo { width:100%; max-height:440px; object-fit:contain; background:#f6f8f7; border-radius:12px }
</style>
