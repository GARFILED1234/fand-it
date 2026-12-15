<script setup>
import { reactive, ref, onBeforeUnmount } from 'vue'
import { ImagePlus } from 'lucide-vue-next'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import 'element-plus/es/components/message/style/css'
import { api } from '../../api'
import { categories, locations } from '../../catalog'
const router = useRouter()
const today = new Date().toLocaleDateString('sv-SE')
const draft = reactive({kind:'LOST',title:'',categoryId:1,locationId:1,color:'',eventDate:today,description:''})
const busy = ref(false), error = ref('')
const picker = ref(null), photo = ref(null), uploading = ref(false), photoError = ref('')
let disposed = false

function discard(id) {
  // A closed tab or an expired login may interrupt deletion. The server also expires abandoned drafts.
  api.delete('/files/' + id).catch(() => {})
}
function clearPhoto() {
  if (photo.value) {
    URL.revokeObjectURL(photo.value.url)
    discard(photo.value.id)
    photo.value = null
  }
  photoError.value = ''
}

async function selectPhoto(event) {
  const file = event.target.files[0]
  event.target.value = ''
  if (!file || uploading.value || busy.value) return
  photoError.value = ''
  if (!['image/jpeg','image/png','image/webp'].includes(file.type)) {
    photoError.value = '请选择 JPG、PNG 或 WebP 图片'
    return
  }
  if (file.size > 5 * 1024 * 1024 || !file.size) {
    photoError.value = '图片不能为空或超过 5 MB'
    return
  }
  uploading.value = true
  const form = new FormData()
  form.append('file', file)
  let next
  try {
    next = await api.post('/files/upload', form, {timeout: 30000})
    const blob = await api.get('/files/' + next.id, {responseType:'blob'})
    if (disposed) { discard(next.id); return }
    const url = URL.createObjectURL(blob)
    clearPhoto()
    photo.value = {id:next.id, url}
  } catch (e) {
    if (next) discard(next.id)
    photoError.value = e.message + (photo.value ? '，已保留原图' : '，可继续无图发布')
  } finally { uploading.value = false }
}

onBeforeUnmount(() => {
  disposed = true
  if (!photo.value) return
  URL.revokeObjectURL(photo.value.url)
  if (!busy.value) discard(photo.value.id)
})

async function submit() {
  if (busy.value || uploading.value) return
  busy.value = true
  try {
    const item = await api.post('/items',{...draft, imageId:photo.value?.id})
    ElMessage.success('已发布')
    await router.push('/items/'+item.id)
  } catch(e) { error.value = e.message }
  finally { busy.value = false }
}
</script>
<template>
  <form class="panel stack" @submit.prevent="submit">
    <RouterLink to="/">← 信息广场</RouterLink>
    <h2>发布一条信息</h2>
    <label>类型<select v-model="draft.kind"><option value="LOST">寻物</option><option value="FOUND">招领</option></select></label>
    <section class="photo-box" aria-label="物品图片">
      <div class="photo-row">
        <img v-if="photo" :src="photo.url" alt="物品图片预览">
        <div class="stack">
          <strong>物品图片 <small>选填 · 1 张</small></strong>
          <small>JPG、PNG 或 WebP，最大 5 MB。选择后上传，发布后公开。请遮挡证件、面部、联系方式和认领特征。</small>
          <input hidden ref="picker" type="file" aria-label="选择物品图片"
            accept="image/jpeg,image/png,image/webp" @change="selectPhoto">
          <div class="row">
            <button type="button" class="row" :disabled="busy || uploading" @click="picker.click()">
              <ImagePlus :size="17"/>{{uploading ? '上传中…' : photo ? '替换图片' : '选择图片'}}
            </button>
            <button type="button" v-if="photo" :disabled="busy || uploading" @click="clearPhoto">移除</button>
          </div>
        </div>
      </div>
      <p v-if="photoError" role="alert">{{photoError}}</p>
    </section>
    <label>物品标题<input required v-model.trim="draft.title" maxlength="60" placeholder="如 白色蓝牙耳机"></label>
    <label>类别<select v-model="draft.categoryId"><option v-for="(v,i) in categories.slice(1)" :key="v" :value="i+1">{{v}}</option></select></label>
    <label>地点<select v-model="draft.locationId"><option v-for="(v,i) in locations.slice(1)" :key="v" :value="i+1">{{v}}</option></select></label>
    <label>颜色<input required v-model.trim="draft.color" maxlength="20"></label>
    <label>丢失或拾取日期<input required type="date" v-model="draft.eventDate" :max="today"></label>
    <label>公开描述<textarea required v-model.trim="draft.description" maxlength="300" placeholder="保留一处特征供核对，勿填写联系方式或证件号"></textarea></label>
    <p role="alert" v-if="error">{{error}}</p>
    <button class="btn" :disabled="busy || uploading">发布并查看匹配</button>
  </form>
</template>
<style scoped>
.photo-box { background:#f4f9f7; border:1px dashed #acd0c3; border-radius:14px; padding:16px }
.photo-row { display:flex; gap:16px; align-items:center }
.photo-row .stack { gap:8px; min-width:0 }
.photo-row img { width:140px; height:140px; object-fit:contain; background:white; border-radius:10px }
.photo-box p { margin-top:8px }
@media(max-width:560px) {
  .photo-row { flex-direction:column }
  .photo-row img { width:100%; height:180px }
}
</style>
