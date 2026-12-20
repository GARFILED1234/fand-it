import test from 'node:test'
import assert from 'node:assert/strict'
import { descriptionBudget, planSuggestion } from '../src/views/item/publishFields.js'

const draft = {
  title: '手填标题',
  color: '绿色',
  categoryId: 1,
  description: '',
  building: '郑东图书馆',
}
const advice = { title: '水杯', categoryId: 3, color: '蓝色', description: '蓝'.repeat(300) }
const bulk = { categoryChosen: true, mode: 'all' }

test('全部采纳仅补空项，保留手选的默认类别', () => {
  const { changes } = planSuggestion(draft, advice, bulk)
  assert.deepEqual(changes, { description: '蓝'.repeat(293) })
  assert.equal(
    descriptionBudget(draft.building, changes.description).prefix.length +
      changes.description.length,
    300
  )
})
test('默认类别未确认时允许补齐，手填描述不替换', () => {
  const { changes } = planSuggestion({ ...draft, description: '手填描述' }, advice, {
    ...bulk,
    categoryChosen: false,
  })
  assert.deepEqual(changes, { categoryId: 3 })
})
test('逐项采纳可替换，描述截断不拆分表情', () => {
  const { changes } = planSuggestion(
    draft,
    { title: '替换', description: '蓝'.repeat(292) + '😀' },
    { mode: 'single' }
  )
  assert.deepEqual(changes, { title: '替换', description: '蓝'.repeat(292) })
})
test('更换或清除地点后重新计算剩余字数', () => {
  assert.equal(descriptionBudget('郑东图书馆', advice.description).excess, 7)
  assert.deepEqual(descriptionBudget('', advice.description), {
    remaining: 300,
    excess: 0,
    prefix: '',
  })
})
