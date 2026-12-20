import { useAccount } from './session.js'
import { test, expect } from '@playwright/test'

test('校园选点与区域联动，提交数字 ID', async ({ page }, info) => {
  await useAccount(page)
  await page.goto('/publish')
  const area = page.getByLabel('地点', { exact: true })
  const launch = page.getByRole('button', { name: '地图选点' })
  const dialog = page.getByRole('dialog')
  for (const [name, id] of [
    ['郑东图书馆', 1],
    ['梅园（学生一食堂）', 2],
    ['综合体育馆', 4],
    ['正园9斋', 5],
    ['学生中心', 6],
    ['55教', 3],
  ]) {
    await launch.click()
    if (id === 1) {
      await dialog.locator('svg image').evaluate((el) => {
        const img = new Image()
        img.src = el.href.baseVal
        return img.decode()
      })
      await dialog.screenshot({ path: info.outputPath('map.png') })
    }
    await dialog.getByRole('button', { name, exact: true }).click()
    await expect(area).toHaveText(name)
    await expect(page.getByRole('status')).toContainText(
      ['', '图书馆', '食堂', '教学楼', '体育馆', '宿舍区', '其他'][id]
    )
  }
  await page.getByLabel('物品标题').fill('地图测试背包')
  await page.getByLabel('颜色').fill('灰色')
  await page.getByLabel('公开描述').fill('教学楼门口')
  const req = page.waitForRequest((r) => r.method() === 'POST' && r.url().endsWith('/api/items'))
  await page.getByRole('button', { name: '发布并查看匹配' }).click()
  expect((await req).postDataJSON().locationId).toBe(3)
  await expect(page.getByRole('heading', { name: '地图测试背包' })).toBeVisible()
})

test('窄屏放大、取消和手动改选', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 770 })
  await useAccount(page)
  await page.goto('/publish')
  const launch = page.getByRole('button', { name: '地图选点' })
  await launch.click()
  await page.getByRole('button', { name: '放大' }).click()
  await page.getByRole('button', { name: '31教', exact: true }).click()
  await launch.click()
  await page.keyboard.press('Escape')
  const area = page.getByLabel('地点', { exact: true })
  await expect(area).toHaveText('31教')
  await area.click()
  await page.getByRole('option', { name: '体育馆', exact: true }).click()
  await expect(page.getByText(/31教 · 发布时/)).toHaveCount(0)
})

test('发布地点覆盖全图与校门，支持手选、搜索和草稿回显', async ({ page }) => {
  await useAccount(page)
  await page.goto('/publish')
  const area = page.getByLabel('地点', { exact: true })
  await area.click()
  await expect(page.getByRole('listbox').getByRole('option')).toHaveCount(121)
  await page.getByRole('option', { name: '茅以升桥' }).click()
  await expect(page.getByRole('status')).toContainText('茅以升桥')
  await page.reload()
  await expect(area).toHaveText('茅以升桥')
  await page.getByText('地图选点').click()
  await page.getByLabel('搜索校园地点').fill('西南')
  await page.getByRole('dialog').getByText('西南门', { exact: true }).click()
  await expect(area).toHaveText('西南门')
  await area.click()
  await page.getByRole('option', { name: '三问园28斋', exact: true }).click()
  await expect(page.getByRole('status')).toContainText('宿舍区')
  // Isolate the legacy client-only edit preview from JWT writes.
  await page.route('**/api/health', (r) => r.fulfill({ json: { identity: 'demo' } }))
  await page.goto('/items/1/edit')
  await area.click()
  await page.getByRole('option', { name: '兰园（学生二食堂）', exact: true }).click()
  await page.getByText('保存本地预览').click()
  await page.getByRole('button', { name: '保存修改' }).click()
  await page.getByText('编辑发布').click()
  await expect(area).toHaveText('兰园（学生二食堂）')
  await expect(page.getByRole('status')).toContainText('兰园（学生二食堂）')
})
