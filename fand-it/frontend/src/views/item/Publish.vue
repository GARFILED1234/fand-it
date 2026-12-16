<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import 'element-plus/es/components/message/style/css'
import { api } from '../../api'
import { categories, locations } from '../../catalog'
const router = useRouter()
const today = new Date().toLocaleDateString('sv-SE')
const draft = reactive({kind:'LOST',title:'',categoryId:1,locationId:1,color:'',eventDate:today,description:''})
const busy = ref(false), error = ref('')
async function submit() {
  if (busy.value) return
  busy.value = true
  try {
    const item = await api.post('/items',draft)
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
    <label>物品标题<input required v-model.trim="draft.title" maxlength="60" placeholder="如 白色蓝牙耳机"></label>
    <label>类别<select v-model="draft.categoryId"><option v-for="(v,i) in categories.slice(1)" :key="v" :value="i+1">{{v}}</option></select></label>
    <label>地点<select v-model="draft.locationId"><option v-for="(v,i) in locations.slice(1)" :key="v" :value="i+1">{{v}}</option></select></label>
    <label>颜色<input required v-model.trim="draft.color" maxlength="20"></label>
    <label>丢失或拾取日期<input required type="date" v-model="draft.eventDate" :max="today"></label>
    <label>公开描述<textarea required v-model.trim="draft.description" maxlength="300" placeholder="保留一处特征供核对，勿填写联系方式或证件号"></textarea></label>
    <p role="alert" v-if="error">{{error}}</p>
    <button class="btn" :disabled="busy">发布并查看匹配</button>
  </form>
</template>
