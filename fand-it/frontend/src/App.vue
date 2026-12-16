<script setup>
import { MapPinCheck, Plus, Mail } from 'lucide-vue-next'
import { actor } from './api'
import { names } from './catalog'
function switchUser(event) {
  actor.value = Number(event.target.value)
  sessionStorage.setItem('demo-id', actor.value)
}
</script>
<template>
  <header><nav class="wrap">
    <RouterLink class="brand" to="/"><MapPinCheck :size="30"/>寻迹 <small>FandIt</small></RouterLink>
    <RouterLink class="mail" to="/messages"><Mail :size="18"/>消息</RouterLink>
    <select aria-label="演示身份" :value="actor" @change="switchUser">
      <option v-for="(name,i) in names.slice(1)" :key="name" :value="i+1">演示 · {{name}}</option>
    </select>
    <RouterLink class="btn" to="/publish"><Plus :size="17"/>发布</RouterLink>
  </nav></header>
  <main class="wrap"><RouterView :key="$route.fullPath + ':' + actor"/></main>
  <footer class="wrap">寻迹 · 校园失物招领　/　本地演示，身份可切换，请勿填写真实个人信息。</footer>
</template>
