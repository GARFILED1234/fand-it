import { test, expect } from '@playwright/test'

test('建筑前缀和采纳的描述合计不超过300字', async ({ page, request }) => {
  test.skip(
    !process.env.FANDIT_TEST_JAR?.includes('board-preview') ||
      process.env.VITE_AI_PATH !== '/test-suggestions',
    '使用联调版和模拟建议接口'
  )
  const data = { username: 'field_' + Date.now(), password: 'DemoOnly_1234' }
  expect((await request.post('/api/auth/register', { data })).ok()).toBeTruthy()
  const login = await request.post('/api/auth/login', { data })
  await page.goto('/')
  await page.evaluate((t) => sessionStorage.setItem('fandit-token', t), (await login.json()).token)
  await page.route('**/api/test-suggestions', (r) =>
    r.fulfill({ json: { title: '建议标题', color: '蓝色', description: '蓝'.repeat(300) } })
  )
  await page.goto('/publish?region=library')
  await page.getByLabel('物品标题').fill('手填标题')
  await page.getByLabel('物品图片').setInputFiles('public/campus-map.jpg')
  await page.route(
    '**/api/test-suggestions',
    (route) => route.fulfill({ json: { title: '唯一建议' } }),
    { times: 1 }
  )
  await page.getByText('AI 识别', { exact: true }).click()
  await page.getByText('全部采纳').click()
  await expect(page.getByLabel('物品标题')).toHaveValue('手填标题')
  await page.getByText('忽略', { exact: true }).click()
  await page.getByText('AI 识别', { exact: true }).click()
  await page.getByText('全部采纳').click()
  await expect(page.getByLabel('公开描述')).toHaveValue('蓝'.repeat(293))
  await expect(page.getByText(/已为地点预留字数/)).toBeVisible()
  const posted = page.waitForResponse(
    (r) => r.url().endsWith('/api/items') && r.request().method() === 'POST'
  )
  await page.getByRole('button', { name: '发布并查看匹配' }).click()
  const response = await posted
  expect(response.request().postDataJSON()).toMatchObject({
    title: '手填标题',
    description: '【郑东图书馆】' + '蓝'.repeat(293),
  })
  expect(response.status()).toBe(201)
})
