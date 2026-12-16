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
