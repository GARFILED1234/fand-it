import { test, expect } from '@playwright/test'

async function signIn(page, name, register = true, password = 'test-only-12345') {
  if (register) {
    await page.getByText('没有账号？创建账号').click()
    await expect(page.getByLabel('确认密码')).toBeVisible()
  }
  await page.getByLabel('用户名').fill(name)
  await page.getByLabel('密码', { exact: true }).fill(password)
  if (register) await page.getByLabel('确认密码').fill(password)
  await page.getByRole('button', { name: register ? '注册并登录' : '登录', exact: true }).click()
  await expect(page.getByLabel('个人中心')).toBeVisible()
}

async function signOut(page) {
  await page.getByLabel('个人中心').click()
  await page.getByText('退出登录').click()
  await page.getByRole('dialog').getByText('退出登录').click()
  await expect(page.getByLabel('用户名')).toBeVisible()
}

test('游客浏览、注册、登录恢复、两人认领归还与通知', async ({ page }) => {
  await page.goto('/?q=白色无线耳机')
  await page.getByText('白色无线耳机', { exact: true }).click()
  await page.getByText(/白色耳机盒.*100 分/).click()
  await expect(page.getByText('登录后认领')).toBeVisible()
  await page.getByRole('link', { name: '发布', exact: true }).click()
  await signIn(page, 'finder')
  await page.getByRole('combobox', { name: '类型', exact: true }).click()
  await page.getByRole('option', { name: '招领', exact: true }).click()
  await page.getByLabel('物品标题').fill('测试耳机盒')
  await page.getByLabel('颜色', { exact: true }).fill('白色')
  await page.getByLabel('公开描述').fill('图书馆')
  await page.getByRole('button', { name: '发布并查看匹配' }).click()
  await expect(page.getByRole('heading', { name: '测试耳机盒' })).toBeVisible()
  const detail = page.url()
  await signOut(page)
  await expect(page.getByRole('button', { name: '登录', exact: true })).toBeVisible()
  await page.goto(detail)
  await page.getByText('登录后认领').click()
  await signIn(page, 'seeker')
  await page.reload()
  await page.getByLabel('认领证明').fill('海星')
  await page.getByRole('button', { name: '提交认领申请' }).click()
  await expect(page.getByText(/申请人.*海星/)).toBeVisible()
  await signOut(page)
  await signIn(page, 'finder', false)
  await page.goto(detail)
  await page.getByRole('button', { name: '通过' }).click()
  await page.getByRole('button', { name: '确认已线下归还' }).click()
  await expect(page.getByText('招领 · 已归还')).toBeVisible()
  await signOut(page)
  await signIn(page, 'seeker', false)
  await page.getByRole('link', { name: '消息', exact: true }).click()
  await page.getByText(/测试耳机盒.*已归还/).click()
  await expect(page).toHaveURL(detail)
})

test('窄屏发布与检索', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 760 })
  await page.goto('/publish')
  await signIn(page, 'mobile')
  await page.getByLabel('物品标题').fill('橙色读卡器')
  await page.getByLabel('颜色', { exact: true }).fill('橙色')
  await page.getByLabel('公开描述').fill('图书馆阅览室')
  await page.getByRole('button', { name: '发布并查看匹配' }).click()
  await expect(page.getByRole('heading', { name: '橙色读卡器' })).toBeVisible()
  await page.getByText('← 信息广场').click()
  await page.getByLabel('关键词').fill('读卡器')
  await page.getByRole('button', { name: '搜索' }).click()
  await expect(page.locator('.tile')).toHaveCount(1)
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(375)
})

test('上传失败保留文字、替换与移除、发布后游客可看照片', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 760 })
  await page.goto('/publish')
  await signIn(page, 'photo_user')
  const title = page.getByLabel('物品标题')
  await title.fill('有照片的水杯')
  const picker = page.getByLabel('物品图片')
  const privacy = '上传前请遮挡人脸、联系方式和证件信息。'
  await expect(page.getByText(privacy)).toBeVisible()
  await expect(picker).toHaveAccessibleDescription(privacy)
  const preview = page.getByRole('img', { name: '物品本地预览' })
  await picker.setInputFiles({
    name: 'broken.png',
    mimeType: 'image/png',
    buffer: Buffer.from('invalid'),
  })
  await expect(page.getByRole('alert')).toContainText('图片无法读取')
  await expect(title).toHaveValue('有照片的水杯')

  async function select(format) {
    const data = await page.evaluate((type) => {
      const canvas = document.createElement('canvas')
      canvas.width = 96
      canvas.height = 64
      canvas.getContext('2d').fillRect(12, 12, 32, 32)
      return canvas.toDataURL('image/' + type).split(',')[1]
    }, format)
    const uploaded = page.waitForResponse((r) => r.url().endsWith('/files/upload'))
    await picker.setInputFiles({
      name: 'photo.' + format,
      mimeType: 'image/' + format,
      buffer: Buffer.from(data, 'base64'),
    })
    const response = await uploaded
    expect(response.status()).toBe(201)
    await expect(page.getByText(/已上传/)).toBeVisible()
    await expect(preview).toHaveJSProperty('naturalWidth', 96)
    return (await response.json()).id
  }
  const first = await select('webp')
  const deleted = page.waitForResponse(
    (r) => r.request().method() === 'DELETE' && r.url().endsWith(first)
  )
  await select('jpeg')
  expect((await deleted).status()).toBe(204)
  await page.getByRole('button', { name: '移除图片' }).click()
  await expect(preview).toHaveCount(0)
  await select('png')
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(375)
  await page.getByLabel('颜色', { exact: true }).fill('白色')
  await page.getByLabel('公开描述').fill('有杯盖')
  await page.getByRole('button', { name: '发布并查看匹配' }).click()
  const image = page.getByRole('img', { name: '有照片的水杯' })
  await expect(image).toHaveJSProperty('naturalWidth', 96)
  const detail = page.url()
  await signOut(page)
  await page.goto('/')
  await expect(page.locator('.tile img[alt="有照片的水杯"]')).toHaveJSProperty('naturalWidth', 96)
  await page.goto(detail)
  await expect(image).toHaveJSProperty('naturalWidth', 96)
})

test('修改昵称与密码后使用新密码登录', async ({ page }) => {
  await page.goto('/account')
  await signIn(page, 'profile_user')
  await expect(page.getByRole('link', { name: '用户管理' })).toHaveCount(0)
  await page.getByLabel('昵称').fill('图书馆小白')
  await page.getByRole('button', { name: '保存资料' }).click()
  await expect(page.getByRole('status')).toHaveText('个人资料已更新。')
  await page.getByLabel('当前密码').fill('test-only-12345')
  const next = 'new-test-only-12345'
  await page.getByLabel('新密码', { exact: true }).fill(next)
  await page.getByLabel('确认新密码').fill(next)
  await page.getByRole('button', { name: '更新密码' }).click()
  await page.getByRole('button', { name: '确认修改' }).click()
  await expect(page.getByRole('status')).toContainText('密码已更新')
  await signIn(page, 'profile_user', false, next)
  await expect(page.getByLabel('昵称')).toHaveValue('图书馆小白')
  await page.goto('/admin/users')
  await expect(page).toHaveURL(/\/$/)
  await expect(page.getByLabel('搜索用户')).toHaveCount(0)
})

test('管理员查询、禁用和恢复，普通账号需重新登录', async ({ page }) => {
  await page.goto('/account')
  await signIn(page, 'managed_user')
  const admin = await page.context().newPage()
  await admin.setViewportSize({ width: 375, height: 760 })
  await admin.goto('/account')
  await signIn(admin, 'admin', false, process.env.FANDIT_E2E_ADMIN)
  await admin.getByRole('link', { name: '用户管理' }).click()
  await admin.getByLabel('搜索用户').fill('managed_user')
  await admin.getByRole('button', { name: '查询' }).click()
  await expect(admin.locator('.entry')).toHaveCount(1)
  await admin.locator('.entry').filter({ hasText: 'managed_user' }).click()
  admin.on('dialog', (dialog) => dialog.accept())
  await admin.getByLabel('处理原因').fill('联调禁用')
  await admin.getByRole('button', { name: '禁用账号' }).click()
  await expect(admin.getByText('禁用 · 联调禁用')).toBeVisible()
  await admin.getByLabel('账号状态').selectOption('false')
  await admin.getByRole('button', { name: '查询' }).click()
  await admin.locator('.entry').filter({ hasText: '已禁用' }).click()
  await expect(admin.getByText('禁用 · 联调禁用')).toBeVisible()
  expect(await admin.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(375)
  await page.reload()
  await expect(page.getByRole('status')).toContainText('登录已失效')
  await expect(page.getByRole('alert')).toHaveCount(0)
  await page.getByLabel('用户名').fill('managed_user')
  await page.getByLabel('密码').fill('test-only-12345')
  await page.getByRole('button', { name: '登录', exact: true }).click()
  await expect(page.getByText('账号已禁用，请联系管理员')).toBeVisible()
  await admin.getByLabel('处理原因').fill('联调恢复')
  await admin.getByRole('button', { name: '恢复账号' }).click()
  await expect(admin.getByText('恢复 · 联调恢复')).toBeVisible()
  await expect(admin.getByText('没有匹配的注册账号。')).toBeVisible()
  await signIn(page, 'managed_user', false)
  await expect(page.getByLabel('昵称')).toBeVisible()
})
