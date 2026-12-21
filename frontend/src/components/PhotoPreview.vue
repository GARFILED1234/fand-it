```vue
<script setup>
import { onBeforeUnmount, ref } from 'vue'
import { ImagePlus, X } from 'lucide-vue-next'
import { api, demo } from '../api'
import { categories } from '../catalog'

const emit = defineEmits(['suggest', 'busy'])

const remote = ref('')
const uploading = ref(false)
const reading = ref(false)
const advice = ref(null)
const drag = ref(false)

const disabled = defineProps({ locked: Boolean })

// Demo 模式只影响 AI 识别方式，不再影响图片上传。
const mock = demo.value

function discard(id) {
  if (id) {
    api.delete('/files/' + id).catch(() => {})
  }
}

function attached() {
  remote.value = ''
}

defineExpose({
  attached,
  imageId: remote
})

const url = ref('')
const suggestion = ref('')
const error = ref('')

let version = 0

function clear() {
  version++

  discard(remote.value)

  remote.value = ''
  advice.value = null

  reading.value = false
  uploading.value = false

  emit('busy', false)

  if (url.value) {
    URL.revokeObjectURL(url.value)
  }

  url.value = ''
  suggestion.value = ''
  error.value = ''
}

onBeforeUnmount(clear)

const tones = [
  ['黑色', 25, 25, 25],
  ['灰色', 128, 128, 128],
  ['白色', 235, 235, 235],
  ['蓝色', 42, 102, 196],
  ['绿色', 55, 145, 65],
  ['红色', 195, 45, 40],
  ['紫色', 145, 65, 176],
  ['黄色', 233, 205, 55],
  ['棕色', 128, 74, 34],
  ['橙色', 239, 130, 35],
  ['粉色', 238, 160, 186]
]

function sample(image) {
  const canvas = document.createElement('canvas')

  canvas.width = canvas.height = 12

  const ctx = canvas.getContext('2d')

  const w = image.naturalWidth
  const h = image.naturalHeight

  ctx.drawImage(
    image,
    w / 4,
    h / 4,
    w / 2,
    h / 2,
    0,
    0,
    12,
    12
  )

  const rgba = ctx.getImageData(0, 0, 12, 12).data

  const counts = new Map()

  for (let i = 0; i < rgba.length; i += 4) {
    if (rgba[i + 3] < 128) continue

    const distance = ([, r, g, b]) =>
      (r - rgba[i]) ** 2
      + (g - rgba[i + 1]) ** 2
      + (b - rgba[i + 2]) ** 2

    const [tone] = tones.reduce(
      (a, b) => distance(a) < distance(b) ? a : b
    )

    counts.set(tone, (counts.get(tone) || 0) + 1)
  }

  return [...counts]
    .sort((a, b) => b[1] - a[1])[0]?.[0] || ''
}

async function choose(e) {
  drag.value = false

  if (disabled.locked) return

  const file =
    e.dataTransfer?.files[0]
    || e.target.files?.[0]

  if (!e.dataTransfer) {
    e.target.value = ''
  }

  if (!file) return

  clear()

  if (
    !['image/jpeg', 'image/png'].includes(file.type)
    || !file.size
    || file.size > 5 * 1024 * 1024
  ) {
    error.value = '请选择 5 MB 以内的 JPG 或 PNG 图片。'
    return
  }

  const id = version

  uploading.value = true
  emit('busy', true)

  const image = new Image()

  image.src = url.value = URL.createObjectURL(file)

  try {
    await image.decode()

    if (id !== version) return

    suggestion.value = sample(image)

    // Demo 和普通模式都上传到后端。
    // api.js 会在 Demo 模式下自动附加 X-Demo-User。
    const form = new FormData()

    form.append('file', file)

    const result = await api.post(
      '/files/upload',
      form,
      { timeout: 30000 }
    )

    if (id !== version) {
      return discard(result.id)
    }

    remote.value = result.id

  } catch (e) {

    if (id === version) {
      clear()

      error.value = image.naturalWidth
        ? '图片上传失败，' + e.message + ' 可重新选择或无图发布。'
        : '图片无法读取，请更换图片或直接手填。'
    }

  } finally {

    if (id === version) {
      uploading.value = false
      emit('busy', false)
    }
  }
}

async function recognize() {
  if (reading.value || uploading.value) return

  if (
    !mock
    && !window.confirm(
      '同意将这张图片发送给 DeepSeek 进行识别吗？图片只用于生成可编辑建议。'
    )
  ) {
    return
  }

  const id = version

  reading.value = true
  advice.value = null
  error.value = ''

  emit('busy', true)

  try {
    let result

    if (mock) {

      await new Promise(done => setTimeout(done, 550))

      result = {
        title: (suggestion.value || '') + '随身物品',
        color: suggestion.value,
        categoryId: 5,
        description: '请补充外观特征和具体位置。'
      }

    } else {

      if (!remote.value) {
        throw Error('请先完成图片上传')
      }

      const response = await api.post(
        '/ai/suggestions',
        {
          imageId: remote.value,
          consent: true
        },
        { timeout: 60000 }
      )

      if (!response.available || !response.suggestion) {
        throw Error('识别暂不可用')
      }

      result = response.suggestion
    }

    if (id !== version) return

    const fields = {}

    for (
      const [key, max]
      of Object.entries({
      title: 60,
      color: 20,
      description: 300
    })
      ) {
      if (
        typeof result[key] === 'string'
        && result[key].trim()
      ) {
        fields[key] = result[key].trim().slice(0, max)
      }
    }

    if (
      Number.isInteger(result.categoryId)
      && result.categoryId > 0
      && categories[result.categoryId]
    ) {
      fields.categoryId = result.categoryId
    }

    if (!Object.keys(fields).length) {
      throw Error()
    }

    advice.value = fields

  } catch {

    if (id === version) {
      error.value = '未取得识别结果，可重试或手动填写。'
    }

  } finally {

    if (id === version) {
      reading.value = false
      emit('busy', false)
    }
  }
}
</script>

<template>
  <div
    class="photo-box"
    :class="{ over: drag }"
    @dragover.prevent="drag = true"
    @dragleave="drag = false"
    @drop.prevent="choose"
  >
    <img
      v-if="url"
      :src="url"
      alt="物品本地预览"
    >

    <div>
      <label class="file">
        <ImagePlus :size="19" />

        {{ url ? '更换图片' : '选择图片' }}

        <input
          type="file"
          aria-label="物品图片"
          accept="image/png,image/jpeg"
          @change="choose"
        >
      </label>

      <small>
        支持拖放 JPG、PNG，最大 5 MB。
        {{ demo
        ? '演示模式：图片上传保存，AI 识别使用本地模拟。'
        : '选择后上传，请遮挡个人信息。'
        }}
      </small>

      <small
        v-if="uploading"
        role="status"
      >
        正在处理图片…
      </small>

      <small v-else-if="remote">
        已上传，发布时附带此图
      </small>

      <button
        v-if="url && !uploading"
        type="button"
        :disabled="reading"
        @click="recognize"
      >
        <span
          v-if="reading"
          class="spin"
        ></span>

        {{
          reading
            ? '识别中…'
            : mock
              ? 'AI 识别演示'
              : 'AI 识别'
        }}
      </button>

      <button
        type="button"
        v-if="suggestion"
        @click="emit('suggest', { color: suggestion })"
      >
        采用中心取色建议 · {{ suggestion }}
      </button>

      <small
        role="alert"
        v-if="error"
      >
        {{ error }}
      </small>
    </div>

    <button
      v-if="url"
      type="button"
      aria-label="移除图片"
      @click="clear"
    >
      <X :size="16" />
    </button>
  </div>

  <section
    v-if="advice"
    class="note"
  >
    <b>
      {{ mock ? '演示建议 · 未调用模型' : '识别建议' }}
    </b>

    <p
      v-for="(value, key) in advice"
      :key="key"
    >
      {{
        ({
          title: '标题',
          color: '颜色',
          description: '描述',
          categoryId: '类别'
        })[key]
      }}

      · {{ key === 'categoryId' ? categories[value] : value }}

      <button
        type="button"
        @click="emit('suggest', { [key]: value })"
      >
        采纳
      </button>
    </p>

    <button
      type="button"
      @click="emit('suggest', advice)"
    >
      全部采纳
    </button>

    <button
      type="button"
      @click="advice = null"
    >
      忽略
    </button>
  </section>
</template>

<style scoped>
.photo-box.over {
  background: #d9f3e7;
  border-color: #126356;
}

.spin {
  display: inline-block;
  width: 14px;
  height: 14px;
  border: 2px solid #126356;
  border-top-color: transparent;
  animation: turn .7s linear infinite;
  border-radius: 50%;
  vertical-align: middle;
  margin-right: 5px;
}

@keyframes turn {
  to {
    transform: rotate(360deg);
  }
}

@media(max-width:440px) {
  .photo-box {
    flex-wrap: wrap;
  }

  .photo-box > div {
    flex: 1;
    min-width: 120px;
  }
}

.photo-box {
  display: flex;
  gap: 14px;
  align-items: center;
  padding: 14px;
  border: 1px dashed #a5c8ba;
  border-radius: 14px;
  background: #f6fbf9;
}

img {
  width: 78px;
  height: 78px;
  object-fit: contain;
  border-radius: 9px;
}

.file {
  display: flex;
  align-items: center;
  color: #096954;
  font-weight: bold;
  cursor: pointer;
  position: relative;
  width: fit-content;
}

.file:focus-within {
  outline: 2px solid #248c79;
}

input {
  position: absolute;
  inset: 0;
  width: 100%;
  opacity: 0;
  cursor: pointer;
  padding: 0;
}

button {
  font-size: 13px;
  padding: 5px 8px;
  margin: 4px 0 0 auto;
  color: #126356;
}

small {
  display: block;
}
</style>
```
