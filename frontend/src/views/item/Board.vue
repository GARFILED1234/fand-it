<script setup>
import { ref, onMounted } from 'vue'
import { Search, MapPin, Headphones, Notebook, CupSoda, ShoppingBag, Package, Umbrella } from 'lucide-vue-next'
import { api } from '../../api'
import { categories, locations, states } from '../../catalog'
const kind = ref(''), category = ref(0), q = ref('')
const list = ref([]), total = ref(0), page = ref(1), pages = ref(1)
const size = 12
const busy = ref(false), error = ref('')
const icons = [Package, Headphones, CupSoda, Notebook, ShoppingBag, Package]
let generation = 0
async function search(reset = true) {
  if (reset) page.value = 1
  const id = ++generation
  busy.value = true
  error.value = ''
  try {
    // 后端 /api/items 返回分页对象：{items,page,size,total,pages}
    const data = await api.get('/items', {
      params: { kind: kind.value, category: category.value, q: q.value, page: page.value, size }
    })
    if (generation === id) {
      list.value = data.items
      total.value = data.total
      pages.value = data.pages
    }
  } catch (e) {
    if (generation === id) error.value = e.message
  } finally {
    if (generation === id) busy.value = false
  }
}
function go(delta) {
  const next = page.value + delta
  if (next < 1 || next > pages.value) return
  page.value = next
  search(false)
}
onMounted(() => search())
</script>
<template>
  <section class="banner">
    <div class="eyebrow">FANDIT　/　校园互助站</div>
    <h1>你在找什么？</h1>
    <form class="search" @submit.prevent="search()">
      <Search :size="20"/><input type="search" v-model="q" placeholder="试试「耳机」或「保温杯」" aria-label="关键词" @search="search()">
      <button class="btn">搜索</button>
    </form>
  </section>
  <div class="toolbar">
    <button v-for="(label,key) in {'':'全部信息',LOST:'我丢了',FOUND:'我捡到'}" :key="key"
      :class="{active:kind===key}" @click="kind=key;search()">{{label}}</button>
    <select v-model="category" aria-label="分类" @change="search()">
      <option v-for="(name,i) in categories" :key="i" :value="i">{{name}}</option>
    </select>
  </div>
  <p v-if="busy">正在加载…</p>
  <p v-else-if="error" role="alert">{{error}} <button @click="search()">重试</button></p>
  <p v-else-if="!list.length">暂时没有符合条件的信息。试试其他关键词，或发布一条新信息。</p>
  <section v-else class="grid">
    <RouterLink v-for="item in list" :key="item.id" class="tile" :to="'/items/'+item.id">
      <div class="art" :class="'cat'+item.categoryId">
        <img v-if="item.hasImage" :src="'/api/items/'+item.id+'/image'" :alt="item.title" loading="lazy"
          @error="item.hasImage=false">
        <component v-else :is="item.title.includes('伞') ? Umbrella : icons[item.categoryId]" :size="50" :stroke-width="1.45"/>
      </div>
      <div class="info">
        <strong :class="item.kind">{{item.kind==='LOST'?'寻物':'招领'}}</strong>
        <small> · {{states[item.status]}}</small>
        <h3>{{item.title}}</h3>
        <small><MapPin :size="13"/> {{locations[item.locationId]}}　{{item.eventDate}}</small>
      </div>
    </RouterLink>
  </section>
  <nav v-if="total > size" class="pager" aria-label="分页">
    <button :disabled="page<=1 || busy" @click="go(-1)">上一页</button>
    <span>第 {{page}} / {{pages}} 页 · 共 {{total}} 条</span>
    <button :disabled="page>=pages || busy" @click="go(1)">下一页</button>
  </nav>
</template>
<style scoped>
.art img { width:100%; height:100%; object-fit:cover; border-radius:inherit }
.pager { display:flex; gap:12px; align-items:center; justify-content:center; margin:20px 0; font-size:14px }
.pager button { padding:6px 14px; border-radius:999px; border:1px solid #d5e5de; background:#fff; cursor:pointer }
.pager button:disabled { opacity:.45; cursor:not-allowed }
</style>