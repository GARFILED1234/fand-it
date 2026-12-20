import { test, expect } from '@playwright/test'

test.skip(!process.env.FANDIT_TEST_JAR?.includes('board-preview'), '需要独立联调版 H2 服务')
test('S01、S02、S07 检索、发布边界和跨页完整性', async ({ request, page }) => {
  const credentials = { username: 'audit_' + Date.now(), password: 'DemoOnly_1234' }
  await request.post('/api/auth/register', { data: credentials })
  const login = await request.post('/api/auth/login', { data: credentials })
  expect(login.ok()).toBeTruthy()
  const headers = { Authorization: 'Bearer ' + (await login.json()).token }
  const query = async (q, category = 0) =>
    (await request.get('/api/items', { params: { q, category } })).json()
  expect((await query('靠窗座位')).items.map((i) => i.id)).toEqual([2])
  expect((await query('靠窗座位', 2)).total).toBe(0)
  const today = new Date(),
    tomorrow = new Date()
  tomorrow.setDate(today.getDate() + 1)
  const prefix = 'S07_' + Date.now()
  const draft = {
    kind: 'LOST',
    title: prefix.padEnd(60, '甲'),
    categoryId: 1,
    locationId: 1,
    color: '蓝'.repeat(20),
    description: '例'.repeat(300),
    eventDate: today.toLocaleDateString('sv-SE'),
  }
  const post = (data) => request.post('/api/items', { headers, data })
  for (const change of [
    { title: draft.title + '乙' },
    { color: draft.color + '色' },
    { description: draft.description + '文' },
    { eventDate: tomorrow.toLocaleDateString('sv-SE') },
    { categoryId: 0 },
    { locationId: 7 },
  ]) {
    expect((await post({ ...draft, ...change })).status()).toBe(400)
  }
  expect((await query(prefix)).total).toBe(0)
  const ids = []
  for (let i = 0; i < 101; i++) {
    const result = await post({ ...draft, title: i ? prefix + '-' + i : draft.title })
    expect(result.status()).toBe(201)
    ids.unshift('/items/' + (await result.json()).id)
  }
  await page.goto('/?q=' + prefix + '&size=36')
  const seen = []
  for (const count of [36, 36, 29]) {
    if (seen.length) await page.getByRole('button', { name: '下一页' }).click()
    const tiles = page.locator('.tile')
    await expect(tiles.first()).toHaveAttribute('href', ids[seen.length])
    await expect(tiles).toHaveCount(count)
    seen.push(...(await tiles.evaluateAll((rows) => rows.map((r) => r.getAttribute('href')))))
  }
  expect(seen).toEqual(ids)
})
