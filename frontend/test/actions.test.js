import test from 'node:test'
import assert from 'node:assert/strict'
import { actions } from '../src/catalog.js'

const item = {kind:'FOUND',status:'OPEN',ownerId:2}
test('仅他人发布的可用招领帖允许申请', () => {
  assert.deepEqual(actions(item,1),['APPLY'])
  assert.deepEqual(actions(item,2),[])
  assert.deepEqual(actions({...item,kind:'LOST'},1),[])
})
test('审核和归还检查身份及状态一致性', () => {
  const pending = {...item,status:'PENDING'}
  assert.deepEqual(actions(pending,2,pending),['APPROVE','REJECT'])
  assert.deepEqual(actions(pending,1,pending),[])
  assert.deepEqual(actions(pending,2,item),[])
  const approved = {...item,status:'APPROVED'}
  assert.deepEqual(actions(approved,2,approved),['RETURN'])
})

import {compileContours} from '../tools/contours.mjs'
import {readFileSync} from 'node:fs'
test('压缩路径逐点还原 108 个区域及内环',()=>{
  const data=JSON.parse(readFileSync(new URL('../src/data/campusContours.json',import.meta.url),'utf8'))
  assert.equal(data.length,108)
  for(const [index,[id,,path]] of compileContours(data).entries()){
    const rings=[]
    let x,y
    for(const [,op,value] of path.matchAll(/([MLhvZ])([^MLhvZ]*)/g)){
      if(op==='Z') continue
      if(op==='M') rings.push([])
      if(op==='h') x+=Number(value)
      else if(op==='v') y+=Number(value)
      else [x,y]=value.split(' ').map(Number)
      rings.at(-1).push([x,y])
    }
    assert.deepEqual(rings,data[index][2],id)
  }
})
