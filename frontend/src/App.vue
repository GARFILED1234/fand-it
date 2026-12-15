<script setup>
import { MapPinCheck, Plus, Mail, Map, UserRound, LayoutGrid } from 'lucide-vue-next'
import { actor } from './api'
import { names } from './catalog'
function switchUser(event) {
  actor.value = Number(event.target.value)
  sessionStorage.setItem('demo-id', actor.value)
}
</script>
<template>
  <RouterView v-if="$route.path === '/map'"/>
  <template v-else>
    <header><nav class="wrap" aria-label="主导航">
      <RouterLink class="brand" to="/"><MapPinCheck :size="30"/>寻迹 <small>FandIt</small></RouterLink>
      <div class="links">
        <RouterLink to="/"><LayoutGrid/>信息广场</RouterLink>
        <RouterLink to="/map?source=board"><Map/>校园地图</RouterLink>
        <RouterLink to="/mine"><UserRound/>我的发布</RouterLink>
        <RouterLink to="/messages"><Mail/>消息</RouterLink>
      </div>
      <select aria-label="演示身份" :value="actor" @change="switchUser">
        <option v-for="(name,i) in names.slice(1)" :key="name" :value="i+1">演示 · {{name}}</option>
      </select>
      <RouterLink class="btn" to="/publish"><Plus :size="17"/>发布</RouterLink>
    </nav></header>
    <main class="wrap"><RouterView :key="$route.path + ':' + actor"/></main>
    <footer class="wrap">寻迹 · 天津大学北洋园校区　/　演示身份可切换，请勿填写真实个人信息。</footer>
  </template>
</template>
