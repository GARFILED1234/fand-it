import { useAccount } from './session.js'
import { test, expect } from '@playwright/test'

test('我的发布编辑、确认与取消', async ({ page }) => {
  // Isolate the legacy client-only edit preview from JWT writes.
  await page.route('**/api/health', (r) => r.fulfill({ json: { identity: 'demo' } }))
  await page.goto('/items/1/edit')
  await page.getByLabel('物品标题').fill('耳机预览修改')
  await page.getByText('保存本地预览').click()
  await page.getByRole('button', { name: '取消' }).click()
  await page.getByText('保存本地预览').click()
  await page.getByRole('button', { name: '保存修改' }).click()
  await expect(page.getByRole('heading', { name: '耳机预览修改' })).toBeVisible()
  await page.getByRole('combobox', { name: '演示身份', exact: true }).click()
  await page.getByRole('option', { name: '演示 · 小周', exact: true }).click()
  await expect(page.getByRole('heading', { name: '白色无线耳机' })).toBeVisible()
})

test('分页排序、图片建议采纳与手填', async ({ page }) => {
  await page.route(/\/api\/items\?/, async (route) => {
    const pageNo = Number(new URL(route.request().url()).searchParams.get('page'))
    const items = Array.from({ length: pageNo === 1 ? 50 : 1 }, (_, i) => ({
      id: (pageNo - 1) * 50 + i + 1,
      title: '第' + ((pageNo - 1) * 50 + i + 1) + '条',
      ownerId: 1,
      categoryId: 1,
      status: 'OPEN',
      kind: 'LOST',
      eventDate: '2026-12-01',
      locationId: 1,
    }))
    await route.fulfill({ json: { items, page: pageNo, pages: 2, total: 51, size: 50 } })
  })
  await page.goto('/')
  await expect(page.getByText(/51 条信息/)).toBeVisible()
  await page.getByRole('combobox', { name: '每页条数', exact: true }).click()
  await page.getByRole('option', { name: '6 条 / 页', exact: true }).click()
  await page.getByRole('combobox', { name: '排序', exact: true }).click()
  await page.getByRole('option', { name: '最早发布', exact: true }).click()
  await expect(page.locator('.tile').first()).toContainText('第1条')
  await page.getByRole('button', { name: '下一页' }).click({ timeout: 4000 })
  await expect(page.locator('.tile').first()).toContainText('第7条')
  await useAccount(page)
  await page.goto('/publish')
  await page.locator('.photo-box').evaluate((el) => {
    const dataTransfer = new DataTransfer()
    dataTransfer.items.add(new File(['test'], 'bad.txt', { type: 'text/plain' }))
    el.dispatchEvent(new DragEvent('drop', { dataTransfer, bubbles: true, cancelable: true }))
  })
  await expect(page.getByRole('alert')).toContainText('5 MB')
  await page.getByLabel('物品图片').setInputFiles('public/campus-map.jpg')
  await page.getByText('AI 识别演示').click()
  await page.getByText('全部采纳').click()
  await expect(page.getByLabel('物品标题')).toHaveValue(/随身物品/)
  await page.getByLabel('物品标题').fill('手动修改')
  await page.getByLabel('移除图片').click()
  await expect(page.getByLabel('物品标题')).toHaveValue('手动修改')
})
