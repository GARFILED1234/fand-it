<script setup>
import Dropdown from '../../components/Dropdown.vue'
import { computed, isReactive, reactive, ref, watch, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ConfirmDialog from '../../components/ConfirmDialog.vue'
import AsyncState from '../../components/AsyncState.vue'
import { api, actor, demo, displayName, saveEdit, previewEdit } from '../../api'
import { categories } from '../../catalog'
import { buildings, findPlace } from '../../campus'
import CampusPicker from '../../components/CampusPicker.vue'
import PhotoPreview from '../../components/PhotoPreview.vue'

import { descriptionBudget, planSuggestion } from './publishFields'

const router = useRouter()
const route = useRoute()
const editing = route.params.id
const confirm = ref()
const photo = ref()
const photoBusy = ref(false)
const record = ref()
const loadError = ref('')
const key = 'fandit:draft:' + (demo.value ? 'demo:' : 'jwt:') + actor.value
const today = new Date().toLocaleDateString('sv-SE')
const blank = {
  kind: 'LOST',
  title: '',
  categoryId: 1,
  locationId: 1,
  color: '',
  eventDate: today,
  description: '',
  building: '',
}
const draft = reactive({ ...blank })
// 类别默认有值，单独记录用户是否已确认过，包括主动选择默认项。
const categoryChosen = ref(false)
const suggestionNotice = ref('')
const budget = computed(() => descriptionBudget(draft.building, draft.description))
const busy = ref(false)
const error = ref('')
const notice = ref('')
const photoKey = ref(0)
const region = buildings.find((b) => b.id === route.query.region)

async function loadForEdit() {
  loadError.value = ''
  try {
    const item = await api.get('/items/' + editing)
    if (item.ownerId !== actor.value || item.status !== 'OPEN')
      throw Error('仅发布人可编辑寻找中的帖子。')
    record.value = item
    const source = previewEdit(item)
    for (const k in blank) draft[k] = source[k] ?? blank[k]
    const tag = draft.description.match(/^【([^】]+)】/)
    const point = findPlace(tag?.[1])
    if (point) {
      draft.building = point.name
      draft.locationId = point.locationId
      draft.description = draft.description.slice(tag[0].length)
    }
  } catch (e) {
    loadError.value = e.message
  }
}

function restoreDraft() {
  try {
    const saved = JSON.parse(sessionStorage.getItem(key))
    if (saved && typeof saved.description === 'string') {
      for (const field of Object.keys(blank)) {
        if (typeof saved[field] === typeof blank[field]) draft[field] = saved[field]
      }
      categoryChosen.value = saved.categoryChosen ?? draft.categoryId !== blank.categoryId
      notice.value = '已恢复本次会话的草稿'
    }
  } catch {
    notice.value = '无法读取草稿，仍可正常发布'
  }
  if (findPlace(draft.building)?.group === '食堂') draft.locationId = 2
}

if (editing) loadForEdit()
else restoreDraft()

watch(
  [draft, categoryChosen],
  () => {
    if (editing) return
    try {
      sessionStorage.setItem(
        key,
        JSON.stringify({ ...draft, categoryChosen: categoryChosen.value })
      )
      notice.value = '文字草稿已保存到当前标签页'
    } catch {
      notice.value = '草稿未保存，请勿关闭页面'
    }
  },
  { flush: 'sync' }
)
if (region && !editing) {
  draft.locationId = region.locationId
  draft.building = region.name
  router.replace('/publish')
}

function applySuggestion(fields, mode) {
  // 兼容原版 PhotoPreview：全部采纳传入响应式建议，逐项采纳传入新建的普通对象。
  // 只有一条建议时也要保护已填内容，不能只按字段数区分。
  mode ??= isReactive(fields) || Object.keys(fields).length > 1 ? 'all' : 'single'
  const result = planSuggestion(draft, fields, { categoryChosen: categoryChosen.value, mode })
  Object.assign(draft, result.changes)
  if (result.changes.categoryId != null) categoryChosen.value = true
  suggestionNotice.value = result.notice
}

watch(
  () => draft.building,
  () => {
    suggestionNotice.value = ''
  }
)

async function reset() {
  if (!(await confirm.value.ask('清空当前身份的文字草稿和预览图片？'))) return
  Object.assign(draft, blank)
  categoryChosen.value = false
  suggestionNotice.value = ''
  photoKey.value++
  sessionStorage.removeItem(key)
  error.value = notice.value = ''
}
let alive = true
onBeforeUnmount(() => {
  alive = false
})

async function submit() {
  if (busy.value || photoBusy.value) return
  error.value = ''
  if (!draft.title || !draft.color || !draft.description) {
    error.value = '标题、颜色和公开描述不能只填写空格。'
    return
  }
  if (budget.value.excess) {
    error.value = '公开描述过长，请缩短后再发布。'
    return
  }
  busy.value = true
  try {
    const { kind, title, categoryId, locationId, color, eventDate, description } = draft
    const fields = {
      title,
      categoryId,
      locationId,
      color,
      eventDate,
      description: budget.value.prefix + description,
    }
    if (editing) {
      if (
        !(await confirm.value.ask(
          demo.value ? '仅在当前标签页预览修改，后端记录不变。' : '保存对这条发布的修改？',
          '保存修改'
        ))
      )
        return
      await saveEdit(record.value, fields)
      if (alive) await router.replace('/items/' + editing)
      return
    }
    const imageId = photo.value?.imageId
    const item = await api.post('/items', { kind, ...fields, ...(imageId ? { imageId } : {}) })
    photo.value?.attached()
    sessionStorage.removeItem(key)
    if (alive) await router.replace('/items/' + item.id)
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}
</script>
<template>
  <ConfirmDialog ref="confirm" />
  <AsyncState
    v-if="editing && !record"
    :loading="!loadError"
    :error="loadError"
    @retry="loadForEdit"
  />
  <form v-else class="panel stack" @submit.prevent="submit">
    <RouterLink to="/">← 信息广场</RouterLink>
    <div>
      <h2>{{ editing ? '编辑发布' : '发布一条信息' }}</h2>
      <small>发布人 · {{ displayName(actor) }}　{{ notice }}</small>
    </div>
    <fieldset class="stack" :disabled="busy">
      <div class="pair">
        <label
          >类型<Dropdown
            label="类型"
            :disabled="!!editing"
            v-model="draft.kind"
            :options="[
              { id: 'LOST', name: '寻物' },
              { id: 'FOUND', name: '招领' },
            ]"
        /></label>
        <label
          >类别<Dropdown
            label="类别"
            v-model="draft.categoryId"
            @change="categoryChosen = true"
            :options="categories.slice(1).map((name, i) => ({ id: i + 1, name }))"
        /></label>
      </div>
      <label
        >物品标题<input
          required
          v-model.trim="draft.title"
          maxlength="60"
          placeholder="如 白色蓝牙耳机"
      /></label>
      <PhotoPreview
        v-if="!editing"
        ref="photo"
        :key="photoKey"
        :locked="busy"
        @busy="photoBusy = $event"
        @suggest="applySuggestion"
      />
      <small v-else
        >编辑时保留原图和发布类型。{{ demo ? '当前为本地编辑预览，仅本标签页可见。' : '' }}</small
      >
      <small v-if="suggestionNotice" role="status">{{ suggestionNotice }}</small>
      <div class="pair">
        <label
          >颜色<input required v-model.trim="draft.color" maxlength="20" placeholder="如 白色"
        /></label>
        <label
          >丢失或拾取日期<input required type="date" v-model="draft.eventDate" :max="today"
        /></label>
      </div>
      <CampusPicker v-model="draft.locationId" v-model:building="draft.building" />
      <label
        >公开描述<textarea
          required
          v-model.trim="draft.description"
          :maxlength="budget.remaining"
          :aria-invalid="budget.excess > 0"
          placeholder="补充具体位置和外观，保留一处特征供核对。请勿填写联系方式或证件号。"
        ></textarea>
      </label>
      <p v-if="budget.excess" role="alert">
        地点占用 {{ budget.prefix.length }} 字，描述超出
        {{ budget.excess }} 字。请缩短描述或更换地点。
      </p>
      <small v-else
        >{{ draft.description.length }} / {{ budget.remaining }} 字 ·
        公开内容请勿包含个人隐私</small
      >
    </fieldset>
    <p role="alert" v-if="error">{{ error }}</p>
    <div class="row">
      <RouterLink v-if="editing" :to="'/items/' + editing">取消编辑</RouterLink
      ><button v-else type="button" :disabled="busy" @click="reset">清空草稿</button>
      <button class="btn" :disabled="busy || photoBusy || budget.excess > 0">
        {{ busy ? '正在提交…' : editing ? (demo ? '保存本地预览' : '保存修改') : '发布并查看匹配' }}
      </button>
    </div>
  </form>
  <!-- 撤销申请尚未纳入组内需求，待审核接口确认后再启用。
  <button v-if="editing && record && !demo" type="button" @click="requestWithdrawal">
    向管理员申请撤销
  </button>
  -->
</template>
<style scoped>
fieldset {
  min-width: 0;
  border: none;
  margin: 0;
  padding: 0;
}
.pair {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}
.btn {
  flex: 1;
}
@media (max-width: 480px) {
  .pair {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
