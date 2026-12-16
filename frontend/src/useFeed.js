import {ref,watch} from 'vue'
import {api} from './api'

export function useFeed(url){
  const data=ref([]),loading=ref(false),error=ref('')
  let sequence=0
  async function load(){
    const current=++sequence
    loading.value=true
    error.value=''
    try{
      const result=await api.get(url())
      if(current===sequence) data.value=result
    }catch(e){
      if(current===sequence) error.value=e.message
    }finally{
      if(current===sequence) loading.value=false
    }
  }
  watch(url,load,{immediate:true})
  return {data,loading,error,load}
}
