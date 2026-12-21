
<script setup>
import Dropdown from '../../components/Dropdown.vue'
import { computed, reactive, ref, watch, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ConfirmDialog from '../../components/ConfirmDialog.vue'
import AsyncState from '../../components/AsyncState.vue'
import { api, actor, demo, displayName, saveEdit, previewEdit } from '../../api'
import { categories } from '../../catalog'
import { buildings, findPlace } from '../../campus'
import CampusPicker from '../../components/CampusPicker.vue'
import PhotoPreview from '../../components/PhotoPreview.vue'

const router = useRouter(), route = useRoute()
const editing = route.params.id
const confirm = ref(), photo = ref(), photoBusy = ref(false), record = ref(), loadError = ref('')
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
  building: ''
}

const draft = reactive({ ...blank })
const busy = ref(false), error = ref(''), notice = ref(''), photoKey = ref(0)

// 暂存 AI 识别结果，等待用户确认
const aiSuggestion = ref(null)

const region = buildings.find(b => b.id === route.query.region)

async function load() {
  loadError.value = ''
  try {
    const item = await api.get('/items/' + editing)
    if (item.ownerId !== actor.value || item.status !== 'OPEN') {
      throw Error('仅发布人可编辑寻找中的帖子。')
    }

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

if (editing) load()
else try {
  const saved = JSON.parse(sessionStorage.getItem(key))
  if (saved && typeof saved.description === 'string') {
    for (const field of Object.keys(blank)) {
      if (typeof saved[field] === typeof blank[field]) {
        draft[field] = saved[field]
      }
    }
    notice.value = '已恢复本次会话的草稿'
  }
} catch {
  notice.value = '无法读取草稿，仍可正常发布'
}

if (findPlace(draft.building)?.group === '食堂') {
  draft.locationId = 2
}

const prefix = computed(() => draft.building ? '【' + draft.building + '】' : '')
const remaining = computed(() => 300 - prefix.value.length)

watch(draft, () => {
  if (editing) return

  try {
    sessionStorage.setItem(key, JSON.stringify(draft))
    notice.value = '文字草稿已保存到当前标签页'
  } catch {
    notice.value = '草稿未保存，请勿关闭页面'
  }
}, { flush: 'sync' })

if (region && !editing) {
  draft.locationId = region.locationId
  draft.building = region.name
  router.replace('/publish')
}

// 接收 AI 识别结果，只暂存，不直接修改表单
function suggest(fields) {
  aiSuggestion.value = fields
}

// 用户确认后，将 AI 结果填入发布表单
function applySuggestion() {
  if (!aiSuggestion.value) return

  const {
    title,
    color,
    description,
    categoryId
  } = aiSuggestion.value

  Object.assign(draft, {
    ...(title != null ? { title } : {}),
    ...(color != null ? { color } : {}),
    ...(description != null ? { description } : {}),
    ...(categoryId != null ? { categoryId } : {})
  })

  aiSuggestion.value = null
}

// 忽略当前 AI 识别结果
function dismissSuggestion() {
  aiSuggestion.value = null
}

async function reset() {
  if (!await confirm.value.ask('清空当前身份的文字草稿和预览图片？')) return

  Object.assign(draft, blank)
  aiSuggestion.value = null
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

  if (draft.description.length > remaining.value) {
    error.value = '公开描述过长，请缩短后再发布。'
    return
  }

  busy.value = true

  try {
    const {
      kind,
      title,
      categoryId,
      locationId,
      color,
      eventDate,
      description
    } = draft

    const fields = {
      title,
      categoryId,
      locationId,
      color,
      eventDate,
      description: prefix.value + description
    }

    if (editing) {
      if (!await confirm.value.ask(
        demo.value ? '仅在当前标签页预览修改，后端记录不变。' : '保存对这条发布的修改？',
        '保存修改'
      )) return

      await saveEdit(record.value, fields)

      if (alive) await router.replace('/items/' + editing)
      return
    }

    const imageId = photo.value?.imageId

    const item = await api.post('/items', {
      kind,
      ...fields,
      ...(imageId ? { imageId } : {})
    })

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
    @retry="load"
  />

  <form v-else class="panel stack" @submit.prevent="submit">
    <RouterLink to="/">← 信息广场</RouterLink>

    <div>
      <h2>{{ editing ? '编辑发布' : '发布一条信息' }}</h2>
      <small>发布人 · {{ displayName(actor) }}　{{ notice }}</small>
    </div>

    <fieldset class="stack" :disabled="busy">
      <div class="pair">
        <label>
          类型
          <Dropdown
            label="类型"
            :disabled="!!editing"
            v-model="draft.kind"
            :options="[
              { id: 'LOST', name: '寻物' },
              { id: 'FOUND', name: '招领' }
            ]"
          />
        </label>

        <label>
          类别
          <Dropdown
            label="类别"
            v-model="draft.categoryId"
            :options="categories.slice(1).map((name, i) => ({ id: i + 1, name }))"
          />
        </label>
      </div>

      <label>
        物品标题
        <input
          required
          v-model.trim="draft.title"
          maxlength="60"
          placeholder="如 白色蓝牙耳机"
        >
      </label>

      <PhotoPreview
        v-if="!editing"
        ref="photo"
        :key="photoKey"
        :locked="busy"
        @busy="photoBusy = $event"
        @suggest="suggest"
      />

      <!-- AI 识别结果展示区 -->
      <div v-if="aiSuggestion" class="ai-suggestion stack">
        <strong>AI 识别结果</strong>

        <p v-if="aiSuggestion.title">
          物品标题：{{ aiSuggestion.title }}
        </p>

        <p v-if="aiSuggestion.color">
          颜色：{{ aiSuggestion.color }}
        </p>

        <p v-if="aiSuggestion.description">
          描述：{{ aiSuggestion.description }}
        </p>

        <p v-if="aiSuggestion.categoryId != null">
          类别：{{ categories[aiSuggestion.categoryId] || '未识别' }}
        </p>

        <small>请核对识别结果，确认后才会填入发布表单。</small>

        <div class="row">
          <button type="button" @click="applySuggestion">
            确认并填入表单
          </button>

          <button type="button" @click="dismissSuggestion">
            忽略结果
          </button>
        </div>
      </div>

      <small v-else-if="editing">
        编辑时保留原图和发布类型。{{ demo ? '当前为本地编辑预览，仅本标签页可见。' : '' }}
      </small>

      <div class="pair">
        <label>
          颜色
          <input
            required
            v-model.trim="draft.color"
            maxlength="20"
            placeholder="如 白色"
          >
        </label>

        <label>
          丢失或拾取日期
          <input
            required
            type="date"
            v-model="draft.eventDate"
            :max="today"
          >
        </label>
      </div>

      <CampusPicker
        v-model="draft.locationId"
        v-model:building="draft.building"
      />

      <label>
        公开描述
        <textarea
          required
          v-model.trim="draft.description"
          :maxlength="remaining"
          placeholder="补充具体位置和外观，保留一处特征供核对。请勿填写联系方式或证件号。"
        ></textarea>
      </label>

      <small>
        {{ draft.description.length }} / {{ remaining }} 字 · 公开内容请勿包含个人隐私
      </small>
    </fieldset>

    <p role="alert" v-if="error">{{ error }}</p>

    <div class="row">
      <RouterLink v-if="editing" :to="'/items/' + editing">
        取消编辑
      </RouterLink>

      <button
        v-else
        type="button"
        :disabled="busy"
        @click="reset"
      >
        清空草稿
      </button>

      <button
        class="btn"
        :disabled="busy || photoBusy"
      >
        {{ busy ? '正在提交…' : editing ? (demo ? '保存本地预览' : '保存修改') : '发布并查看匹配' }}
      </button>
    </div>
  </form>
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

.ai-suggestion {
  padding: 12px;
  border: 1px solid #d8d8d8;
  border-radius: 8px;
  background: #f8f9fa;
}

.ai-suggestion p {
  margin: 0;
  overflow-wrap: anywhere;
}

@media (max-width: 480px) {
  .pair {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
