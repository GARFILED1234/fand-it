<script setup>
import { boardPreview, demo } from '../../api'
import ExamplePhoto from '../../components/ExamplePhoto.vue'
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { api, actor, displayName, previewEdit } from '../../api'
import { locations, categories, states, actions } from '../../catalog'
const path = '/items/'+useRoute().params.id
const board=window.history.state?.board || '/'
const loading=ref(true), matchError=ref('')
const item = ref(), claim = ref(), matches = ref([]), proof = ref(''), error = ref(''), notice = ref(''), busy = ref(false)
const allowed = computed(() => actor.value && item.value ? actions(item.value,actor.value,claim.value) : [])
const labels = {APPLY:'提交认领申请',APPROVE:'通过',REJECT:'驳回',RETURN:'确认已线下归还'}
async function load() {
  loading.value=true
  error.value = ''
  notice.value=''
  matchError.value=''
  let ok=true
  try {
    const [record,suggestions,current] = await Promise.allSettled([api.get(path),api.get(path+'/matches'),actor.value ? api.get(path+'/claim') : null])
    if(record.status==='rejected') throw record.reason
    item.value=previewEdit(record.value)
    matches.value=suggestions.value || []
    if(suggestions.status==='rejected') matchError.value='暂时无法获取匹配建议。'
    claim.value=current.value
    if(current.status==='rejected') throw current.reason
  } catch(e) { error.value = e.message; ok=false }
  finally { loading.value=false }
  return ok
}
async function act(action) {
  if(busy.value || loading.value || !allowed.value.includes(action)) return
  busy.value = true
  try {
    await api.post(path+'/claim',{action,proof:proof.value,claimId:claim.value?.id})
    proof.value = ''
    await load()
  } catch(e) {
    if (e.status===409) {
      // 状态已被他人改变：只重新读取，不重放本次写请求。
      const ok=await load()
      if(ok) notice.value='状态已变化，已刷新为最新状态，请重新核对。'
    } else error.value = e.message
  }
  finally { busy.value = false }
}
onMounted(load)
</script>
<template>
  <section class="panel stack">
    <RouterLink :to="board">{{board.startsWith('/mine')?'← 我的发布':'← 信息广场'}}</RouterLink>
    <p v-if="loading" role="status">正在核对物品状态…</p>
    <p v-if="error" role="alert">{{error}} <button @click="load">刷新</button></p>
    <p v-if="notice" role="status" class="note">{{notice}}</p>
    <template v-if="item && !loading">
      <div><strong :class="item.kind">{{item.kind==='FOUND'?'招领':'寻物'}} · {{states[item.status]}}</strong>　{{displayName(item.ownerId)}} 发布</div>
      <h2>{{item.title}}</h2>
      <small v-if="item.preview">本地编辑预览 · 仅本标签页可见，匹配依据仍为原始记录。</small>
      <RouterLink v-if="(boardPreview || demo) && item.ownerId===actor && item.status==='OPEN'" :to="path+'/edit'">编辑发布 →</RouterLink>
      <RouterLink v-if="!actor && item.kind==='FOUND' && item.status==='OPEN'" :to="{path:'/login',query:{next:path}}">登录后认领 →</RouterLink>
      <ExamplePhoto :item="item" style="--photo-size:min(100%,260px)"/>
      <small>{{categories[item.categoryId]}}　/　{{item.color}}　/　{{locations[item.locationId]}}　/　{{item.eventDate}}</small>
      <p>{{item.description}}</p>
      <p class="note" v-if="claim">申请人 {{displayName(claim.applicantId)}} · 特征证明　{{claim.proof}}</p>
      <p v-if="item.status==='RETURNED'" class="note">物品已归还，认领流程结束。</p>
      <p v-else-if="item.status==='PENDING'" class="note">已提交申请，等待拾取者核对特征。</p>
      <p v-else-if="item.status==='APPROVED'" class="note">审核已通过，双方线下交接后，由拾取者确认归还。</p>
      <label v-if="!error && allowed.includes('APPLY')">认领证明<textarea v-model.trim="proof" maxlength="300" placeholder="请用虚构特征说明物品归属，不要填写证件号或电话"></textarea></label>
      <div v-if="!error && allowed.length" class="row">
        <button v-for="key in allowed" :key="key" :class="{btn:key!=='REJECT'}"
          :disabled="busy || (key==='APPLY' && !proof)" @click="act(key)">{{labels[key]}}</button>
      </div>
      <template v-if="item.status==='OPEN'">
        <h3>可能匹配的物品</h3>
        <small>按类别、颜色、地点和日期评分，分数仅供核对。</small>
        <p v-if="matchError" role="alert">{{matchError}} <button @click="load">重试匹配</button></p>
        <p v-else-if="!matches.length">暂时没有候选物品。</p>
        <RouterLink class="note" v-for="m in matches" :to="{path:'/items/'+m.item.id,state:{board}}" :key="m.item.id">
          <b>{{m.item.title}}　{{m.score}} 分 ↗</b><br><small>{{m.reasons.join('　')}}</small>
        </RouterLink>
      </template>
    </template>
  </section>
</template>
