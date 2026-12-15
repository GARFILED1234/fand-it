<script setup>
import { onBeforeUnmount, ref } from 'vue'
import { ImagePlus, X } from 'lucide-vue-next'
const emit=defineEmits(['suggest'])
const url=ref(''), suggestion=ref(''), error=ref('')
let version=0
function clear(){
  version++
  if(url.value) URL.revokeObjectURL(url.value)
  url.value=suggestion.value=error.value=''
}
onBeforeUnmount(clear)
const tones=[
  ['黑色',25,25,25],['灰色',128,128,128],['白色',235,235,235],['蓝色',42,102,196],
  ['绿色',55,145,65],['红色',195,45,40],['紫色',145,65,176],['黄色',233,205,55],
  ['棕色',128,74,34],['橙色',239,130,35],['粉色',238,160,186]
]
function sample(image){
  const canvas=document.createElement('canvas')
  canvas.width=canvas.height=12
  const ctx=canvas.getContext('2d')
  const w=image.naturalWidth,h=image.naturalHeight
  ctx.drawImage(image,w/4,h/4,w/2,h/2,0,0,12,12)
  const rgba=ctx.getImageData(0,0,12,12).data
  const counts=new Map()
  for(let i=0;i<rgba.length;i+=4){
    if(rgba[i+3]<128) continue
    const distance=([,r,g,b])=>(r-rgba[i])**2+(g-rgba[i+1])**2+(b-rgba[i+2])**2
    const [tone]=tones.reduce((a,b)=>distance(a)<distance(b)?a:b)
    counts.set(tone,(counts.get(tone)||0)+1)
  }
  return [...counts].sort((a,b)=>b[1]-a[1])[0]?.[0]||''
}
async function choose(e){
  const file=e.target.files[0]
  e.target.value=''
  if(!file) return
  clear()
  if(!['image/jpeg','image/png','image/webp'].includes(file.type)||file.size>5*1024*1024){
    error.value='请选择 5 MB 以内的 JPG、PNG 或 WebP 图片。'
    return
  }
  const id=version
  const image=new Image()
  image.src=url.value=URL.createObjectURL(file)
  try {
    await image.decode()
    if(id===version) suggestion.value=sample(image)
  }catch{
    if(id===version){clear();error.value='图片无法读取，请更换图片或直接手填。'}
  }
}
</script>
<template>
  <div class="photo-box">
    <img v-if="url" :src="url" alt="物品本地预览">
    <div>
      <label class="file"><ImagePlus :size="19"/>{{url?'更换图片':'选择图片'}}<input type="file" aria-label="物品图片" accept="image/png,image/jpeg,image/webp" @change="choose"></label>
      <small>可选 · 本地预览与取色，图片不会上传或保存。</small>
      <button type="button" v-if="suggestion" @click="emit('suggest',suggestion)">采用中心取色建议 · {{suggestion}}</button>
      <small role="alert" v-if="error">{{error}}</small>
    </div>
    <button v-if="url" type="button" aria-label="移除图片" @click="clear"><X :size="16"/></button>
  </div>
</template>
<style scoped>
.photo-box{display:flex;gap:14px;align-items:center;padding:14px;border:1px dashed #a5c8ba;border-radius:14px;background:#f6fbf9}
img{width:78px;height:78px;object-fit:contain;border-radius:9px}
.file{display:flex;align-items:center;color:#096954;font-weight:bold;cursor:pointer;position:relative;width:fit-content}
.file:focus-within{outline:2px solid #248c79}
input{position:absolute;inset:0;width:100%;opacity:0;cursor:pointer;padding:0}
button{font-size:13px;padding:5px 8px;margin:4px 0 0 auto;color:#126356}
small{display:block}
</style>
