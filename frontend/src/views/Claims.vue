<script setup>
import {ref,computed} from 'vue'
import {states} from '../catalog'
import Dropdown from '../components/Dropdown.vue'
import AsyncState from '../components/AsyncState.vue'
import {useFeed} from '../useFeed'
const pending=ref(false),status=ref('')
const {data,loading,error,load}=useFeed(()=>'/my/claims?pending='+pending.value)
const labels={PENDING:states.PENDING,APPROVED:states.APPROVED,REJECTED:'已驳回',RETURNED:states.RETURNED}
const choices=computed(()=>[{id:'',name:'全部状态'},...Object.entries(labels)
  .filter(([id])=>!pending.value || ['PENDING','APPROVED'].includes(id)).map(([id,name])=>({id,name}))])
const rows=computed(()=>data.value.filter(c=>!status.value || c.status===status.value))
</script>
<template>
<section class="panel stack">
  <h2>我的认领</h2>
  <div class="feedbar">
    <button v-for="(name,i) in ['我的申请','待办']" :key="name" :class="{btn:pending===!!i}" @click="pending=!!i;status=''">{{name}}</button>
    <Dropdown label="认领状态" v-model="status" :options="choices"/>
    <button @click="load">刷新</button>
  </div>
  <small>{{pending?'请审核收到的申请，交付实物后再确认归还。':'这里记录你提交的每一次申请，点击查看物品最新状态。'}}</small>
  <AsyncState v-if="loading || error || !rows.length" :loading="loading" :error="error" :empty="pending?'暂无待办':'暂无认领申请'" @retry="load"/>
  <template v-else>
    <template v-for="c in rows" :key="c.id">
      <RouterLink v-if="c.title" class="feedrow" :to="'/items/'+c.itemId">
        <div>{{c.title}}<br><small>申请 #{{c.id}} · {{c.time.slice(0,16)}}</small></div>
        <strong>{{labels[c.status] || c.status}} ›</strong>
      </RouterLink>
      <div v-else class="feedrow">
        <div>帖子已下架<br><small>申请 #{{c.id}} · {{c.time.slice(0,16)}}</small></div>
        <strong>{{labels[c.status] || c.status}}</strong>
      </div>
    </template>
  </template>
</section>
</template>
