<script setup>
import Dropdown from '../../components/Dropdown.vue'
import ExamplePhoto from '../../components/ExamplePhoto.vue'
import { computed, ref, watch, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  Search,
  MapPin,
  Headphones,
  Notebook,
  CupSoda,
  ShoppingBag,
  Package,
  Umbrella,
  ArrowUpRight,
  Pencil,
} from 'lucide-vue-next'
import AsyncState from '../../components/AsyncState.vue'
import { fetchItems, actor, displayName, previewEdit } from '../../api'
import { categories, locations, states } from '../../catalog'
const route = useRoute(),
  router = useRouter()
const mine = route.path === '/mine'
const kind = ref(''),
  category = ref(0),
  area = ref(0),
  status = ref(''),
  q = ref('')
const list = ref([]),
  busy = ref(true),
  error = ref('')
const icons = [Package, Headphones, CupSoda, Notebook, ShoppingBag, Package]
const sort = ref('latest'),
  page = ref(1),
  size = ref(9),
  limited = ref(false)
const sorts = { latest: '最新发布', oldest: '最早发布', date: '事件日期', open: '寻找中优先' }
const compare = {
  latest: (a, b) => b.id - a.id,
  oldest: (a, b) => a.id - b.id,
  date: (a, b) => b.eventDate.localeCompare(a.eventDate) || b.id - a.id,
  open: (a, b) => Number(b.status === 'OPEN') - Number(a.status === 'OPEN') || b.id - a.id,
}
const results = computed(() =>
  list.value
    .filter(
      (item) =>
        (!mine || item.ownerId === actor.value) &&
        (!area.value || item.locationId === area.value) &&
        (!status.value || item.status === status.value)
    )
    .sort(compare[sort.value])
)
const pages = computed(() => Math.max(1, Math.ceil(results.value.length / size.value)))
const current = computed(() => Math.min(page.value, pages.value))
const visible = computed(() =>
  results.value.slice((current.value - 1) * size.value, current.value * size.value)
)
function turn(n) {
  router.push({ path: route.path, query: { ...route.query, page: n } })
  document.querySelector('.toolbar')?.scrollIntoView({ block: 'start' })
}
function search(reset = false) {
  if (reset) q.value = ''
  const query = reset
    ? {}
    : {
        kind: kind.value || undefined,
        category: category.value || undefined,
        sort: sort.value,
        size: size.value,
        area: area.value || undefined,
        status: status.value || undefined,
        q: q.value.trim() || undefined,
      }
  router.replace({ path: route.path, query })
}
let generation = 0,
  request,
  previous
onBeforeUnmount(() => request?.abort())
async function load() {
  request?.abort()
  request = new AbortController()
  const id = ++generation
  busy.value = true
  error.value = ''
  try {
    const data = await fetchItems(
      { kind: kind.value, category: category.value, q: q.value.trim() },
      request.signal
    )
    if (id === generation) {
      list.value = data.items.map(previewEdit)
      limited.value = data.limited
    }
  } catch (e) {
    if (id === generation) error.value = e.message
  } finally {
    if (id === generation) busy.value = false
  }
}
watch(
  () => route.query,
  (query) => {
    if (route.path !== (mine ? '/mine' : '/')) return
    kind.value = ['LOST', 'FOUND'].includes(query.kind) ? query.kind : ''
    category.value = categories[Number(query.category)] ? Number(query.category) : 0
    area.value = locations[Number(query.area)] ? Number(query.area) : 0
    status.value = Object.hasOwn(states, query.status) ? query.status : ''
    q.value = typeof query.q === 'string' ? query.q : ''
    sort.value = Object.hasOwn(sorts, query.sort) ? query.sort : 'latest'
    size.value = [6, 9, 18, 36].includes(Number(query.size)) ? Number(query.size) : 9
    page.value = Math.max(1, parseInt(query.page, 10) || 1)
    const key = JSON.stringify([kind.value, category.value, q.value])
    if (key !== previous) {
      previous = key
      load()
    }
  },
  { immediate: true }
)

function selectKind(key) {
  kind.value = key
  search()
}
</script>
<template>
  <section class="banner" :class="{ personal: mine }">
    <div class="eyebrow">
      {{ mine ? displayName(actor) + '　/　个人记录' : '天津大学　/　北洋园校区' }}
    </div>
    <h1>{{ mine ? '我的发布' : '你在找什么？' }}</h1>
    <form class="search" @submit.prevent="search()">
      <Search :size="20" /><input
        type="search"
        v-model="q"
        placeholder="搜索物品名称或描述"
        aria-label="关键词"
        maxlength="100"
        @search="search()"
      />
      <button class="btn">搜索</button>
    </form>
    <RouterLink v-if="!mine" class="explore" to="/map"
      >按建筑查看校园地图 <ArrowUpRight :size="16"
    /></RouterLink>
    <small v-else>仅本人可编辑寻找中的帖子，进入认领流程后将锁定。</small>
  </section>
  <div class="toolbar">
    <div class="tabs">
      <button
        v-for="(label, key) in { '': '全部信息', LOST: '寻物', FOUND: '招领' }"
        :key="key"
        :aria-pressed="kind === key"
        :class="{ active: kind === key }"
        @click="selectKind(key)"
      >
        {{ label }}
      </button>
    </div>
    <div class="refine">
      <Dropdown
        v-model="category"
        label="分类"
        :options="categories.map((name, id) => ({ name, id }))"
        @change="search()"
      />
      <Dropdown
        v-model="area"
        label="区域"
        :options="locations.map((name, id) => ({ name: name || '全部区域', id }))"
        @change="search()"
      />
      <Dropdown
        v-model="status"
        label="状态"
        :options="Object.entries({ '': '全部状态', ...states }).map(([id, name]) => ({ id, name }))"
        @change="search()"
      />
    </div>
  </div>
  <AsyncState v-if="busy || error" :loading="busy" :error="error" :count="6" @retry="load" />
  <template v-else>
    <div class="summary">
      <small aria-live="polite"
        >{{ results.length }} 条信息 · {{ sorts[sort]
        }}{{ limited ? ' · 仅检索最近 100 条匹配记录' : '' }}</small
      >
      <Dropdown
        label="排序"
        v-model="sort"
        :options="Object.entries(sorts).map(([id, name]) => ({ id, name }))"
        @change="search()"
      />
      <button v-if="Object.keys(route.query).length || q" @click="search(true)">清空筛选</button>
    </div>
    <AsyncState v-if="!results.length" empty="没有找到符合条件的信息"
      ><RouterLink to="/publish">发布一条新信息 →</RouterLink></AsyncState
    >
    <section v-else class="grid">
      <article class="record" v-for="item in visible" :key="item.id">
        <RouterLink
          class="tile"
          :to="{ path: '/items/' + item.id, state: { board: route.fullPath } }"
        >
          <ExamplePhoto :item="item" style="--photo-size: clamp(80px, 8vw, 102px)">
            <div class="art" :class="'cat' + item.categoryId">
              <component
                :is="item.title.includes('伞') ? Umbrella : icons[item.categoryId]"
                :size="42"
                :stroke-width="1.45"
              />
            </div>
          </ExamplePhoto>
          <div class="info">
            <strong :class="item.kind">{{ item.kind === 'LOST' ? '寻物' : '招领' }}</strong>
            <small> · {{ states[item.status] }}</small>
            <h3>{{ item.title }}</h3>
            <small v-if="item.preview">本地编辑预览 · </small>
            <small
              ><MapPin :size="13" /> {{ locations[item.locationId] }}　{{ item.eventDate }}</small
            >
          </div>
        </RouterLink>
        <RouterLink
          class="edit"
          v-if="actor && item.ownerId === actor && item.status === 'OPEN'"
          :to="'/items/' + item.id + '/edit'"
          :aria-label="'编辑 ' + item.title"
        >
          <Pencil :size="14" aria-hidden="true" />编辑
        </RouterLink>
      </article>
    </section>
    <div v-if="results.length" class="pagination row">
      <Dropdown
        label="每页条数"
        v-model="size"
        :options="[6, 9, 18, 36].map((id) => ({ id, name: id + ' 条 / 页' }))"
        @change="search()"
      />
      <button :disabled="current <= 1" @click="turn(current - 1)">上一页</button>
      <span>{{ current }} / {{ pages }}</span>
      <button :disabled="current >= pages" @click="turn(current + 1)">下一页</button>
    </div>
  </template>
</template>

<style scoped>
.record {
  position: relative;
  min-width: 0;
}
.record .tile {
  height: 100%;
}
.record:has(.edit) .tile {
  padding-top: 32px;
}
.edit {
  position: absolute;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: #146d58;
  top: 6px;
  right: 10px;
  font-size: 13px;
  padding: 4px 9px;
  background: #edf7f4;
  border-radius: 8px;
}
.edit:hover,
.edit:focus-visible {
  background: #d7efe6;
}
.summary,
.pagination {
  gap: 10px;
  flex-wrap: wrap;
}
.summary :deep(.dropdown button),
.pagination > :not(.dropdown),
.pagination :deep(.dropdown button) {
  padding: 6px 10px;
  font-size: 13px;
}
.summary .dropdown {
  margin-left: auto;
}
.pagination {
  justify-content: center;
  margin-top: 24px;
}
@media (max-width: 420px) {
  .pagination {
    gap: 4px;
  }
  .pagination > :not(.dropdown),
  .pagination :deep(.dropdown button) {
    padding: 6px;
  }
}
</style>
