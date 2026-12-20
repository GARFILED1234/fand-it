<script setup>
import Dropdown from './components/Dropdown.vue'
import AsyncState from './components/AsyncState.vue'
import { MapPinCheck, Plus, Mail, Map, UserRound, LayoutGrid } from 'lucide-vue-next'
import { actor, user, demo, switchDemo, boardPreview } from './api'
import { names } from './catalog'
</script>
<template>
  <RouterView v-if="$route.path === '/map'"/>
  <template v-else>
    <header><nav class="wrap" aria-label="主导航">
      <RouterLink class="brand" to="/"><MapPinCheck :size="30"/>寻迹 <small>FandIt</small></RouterLink>
      <div class="links">
        <RouterLink to="/"><LayoutGrid/>信息广场</RouterLink>
        <RouterLink to="/map"><Map/>校园地图</RouterLink>
        <RouterLink to="/mine"><UserRound/>我的发布</RouterLink>
        <RouterLink v-if="boardPreview && actor" to="/claims">我的认领</RouterLink>
        <RouterLink v-if="user?.role==='ADMIN'" to="/admin">管理后台</RouterLink>
        <RouterLink to="/messages"><Mail/>消息</RouterLink>
      </div>
      <RouterLink v-if="actor" to="/account" class="account" title="个人中心" aria-label="个人中心"><UserRound :size="18"/><span>个人中心</span></RouterLink>
      <RouterLink v-else to="/login">登录</RouterLink>
      <Dropdown v-if="demo && actor" label="演示身份" :model-value="actor" @change="switchDemo" :options="names.slice(1).map((name,i)=>({id:i+1,name:'演示 · '+name}))"/>
      <RouterLink class="btn" to="/publish"><Plus :size="17"/>发布</RouterLink>
    </nav></header>
    <main class="wrap">
      <AsyncState v-if="!$route.matched.length" loading style="margin-top:30px"/>
      <RouterView v-else-if="!$route.meta.login || actor" :key="$route.path + ':' + actor"/>
    </main>
    <footer class="wrap">寻迹 · 天津大学北洋园校区　/　{{demo?'演示身份可切换，请勿填写真实个人信息。':'请通过站内消息核对物品特征。'}}</footer>
  </template>
</template>
<style scoped>
.links{flex-wrap:wrap;row-gap:0}
@media(max-width:1120px){.links{column-gap:10px}.links svg{display:none}}
.account{display:flex;align-items:center;gap:5px;white-space:nowrap}
@media(max-width:1140px){.account span{display:none}}
@media(min-width:801px) and (max-width:940px){.links{gap:9px;font-size:13px}.brand small{display:none}nav{gap:6px}}
@media(max-width:380px){nav .dropdown{max-width:95px}.brand{font-size:16px}}
</style>
