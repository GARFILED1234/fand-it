import { seedItems } from './session.js'
import { test, expect } from '@playwright/test'

test('悬浮、锁定、筛选和发布', async ({ page }, info) => {
  const errors = []
  page.on('pageerror', (e) => errors.push(e.message))
  await page.setViewportSize({ width: 1440, height: 960 })
  await page.route('**/api/items?*', (route) =>
    route.fulfill({
      json: ['郑东图书馆', '郑东图书馆', '青年湖'].map((name, i) => ({
        id: 101 + i,
        title: '耳机' + i,
        description: '【' + name + '】门口',
        kind: 'LOST',
        status: 'OPEN',
        categoryId: 1,
        eventDate: '2026-12-10',
      })),
    })
  )
  await page.goto('/map')
  const lib = page.getByRole('button', { name: '郑东图书馆', exact: true })
  const feed = page.locator('.feed a')
  await expect(lib).toBeVisible()
  await page.waitForTimeout(500)
  await page.screenshot({ path: info.outputPath('desktop.png'), fullPage: true })
  await lib.hover()
  await expect(page.locator('.map-tip')).toContainText('郑东图书馆')
  await expect(page.locator('.dim')).toHaveCount(0)
  await expect(page.locator('.target')).toHaveCount(108)
  await expect(page.locator('.hot .shape')).toHaveCSS('fill', 'rgb(242, 196, 113)')
  await expect(
    page.locator('.map-pane').getByRole('button', { name: /环校河|中心水系|明德北道/ })
  ).toHaveCount(0)
  await lib.click()
  const labels = page.locator('.map-pane svg > .labels:last-child > text')
  await expect(labels).toHaveText(['郑东图书馆'])
  await expect(labels).toHaveCSS('pointer-events', 'none')
  // The bounding box centre is in the courtyard. Hover the north wing.
  await page
    .getByRole('button', { name: '46教', exact: true })
    .hover({ position: { x: 20, y: 3 }, timeout: 3000 })
  await expect(labels).toHaveText(['郑东图书馆', '46教'])
  await expect(lib).toHaveCSS('outline-style', 'none')
  await expect(feed).toHaveCount(2)
  await page
    .getByRole('button', { name: '青年湖', exact: true })
    .hover({ position: { x: 48, y: 61 } })
  await expect(page.locator('.caption')).toContainText('青年湖')
  await expect(lib).toHaveCSS('outline-style', 'none')
  await expect(feed).toHaveCount(2)
  await lib.click()
  expect(await feed.count()).toBe(3)
  await page.getByRole('searchbox').fill('青年湖')
  await expect(page.locator('.match')).toHaveCount(1)
  await expect(feed).toHaveCount(1)
  await expect(feed.first()).toHaveAttribute('href', '/items/103')
  await page.getByRole('button', { name: '数码产品', exact: true }).click()
  await page.getByRole('searchbox').fill('')
  await expect(feed.first()).toContainText('数码产品')
  await lib.click()
  await expect(page.getByRole('link', { name: '发布到广场' })).toHaveAttribute(
    'href',
    '/publish?region=library'
  )
  await expect(page.locator('.locked .count')).toHaveText('2')
  await page.getByRole('button', { name: '地图复位' }).click()
  const blank = await page.locator('.map-pane').evaluate((el) => {
    const r = el.getBoundingClientRect()
    for (let y = 100; y < r.height - 40; y += 25)
      for (let x = 110; x < r.width - 40; x += 25)
        if (document.elementFromPoint(r.left + x, r.top + y)?.localName === 'image') return { x, y }
  })
  expect(blank).toBeTruthy()
  await page.locator('.map-pane').click({ position: blank })
  await expect(page.locator('.locked')).toHaveCount(0)
  await expect(feed).toHaveCount(3)
  expect(errors).toEqual([])
})

test('按住楼宇拖动不触发选中、滚轮缩放、示例实物图', async ({ page }, info) => {
  await page.goto('/map')
  const pane = page.locator('.map-pane')
  const svg = pane.locator('svg')
  const lib = page.getByRole('button', { name: '郑东图书馆', exact: true })
  await lib.hover({ timeout: 8000 })
  const start = await pane.evaluate((el) => el.scrollLeft)
  const rect = await lib.boundingBox()
  await page.mouse.down()
  await page.mouse.move(rect.x + 90, rect.y + 30, { steps: 8 })
  await page.mouse.up()
  await expect(page.locator('.locked')).toHaveCount(0)
  expect(await pane.evaluate((el) => el.scrollLeft)).toBeLessThan(start - 30)
  const initial = (await svg.boundingBox()).width
  await page.mouse.wheel(0, -150)
  await expect.poll(async () => (await svg.boundingBox()).width).toBeGreaterThan(initial)
  await page.mouse.wheel(0, 180)
  await expect.poll(async () => (await svg.boundingBox()).width).toBeLessThan(initial)
  await seedItems(page)
  await page.goto('/')
  await expect(page.locator('.tile .example-photo')).toHaveCount(6)
  await page
    .locator('.tile img')
    .first()
    .evaluate((img) => img.decode())
  await page.screenshot({ path: info.outputPath('examples.png'), fullPage: true })
})

test('窄屏布局', async ({ page }, info) => {
  await page.setViewportSize({ width: 375, height: 812 })
  await page.goto('/map')
  const summary = page.getByRole('region', { name: '区域概况' })
  await expect(summary).toContainText('条信息')
  await expect(summary.locator('svg')).toHaveCount(0)
  await page.waitForTimeout(400)
  await page.screenshot({ path: info.outputPath('mobile.png'), fullPage: true })
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(375)
  const map = await page.locator('.map-shell').boundingBox()
  const list = await page.locator('aside').boundingBox()
  expect(list.y).toBeGreaterThanOrEqual(map.y + map.height)
  const card = page.locator('.feed a').first()
  await expect(card).toHaveAttribute('href', /^\/items\/\d+$/)
  const path = await card.getAttribute('href')
  await card.click()
  await expect(page).toHaveURL(path)
  await page.goBack()
  await expect(page).toHaveURL('/map')
  await expect(card).toBeVisible()
})

test('base and all contours share the same pixel grid', async ({ page }) => {
  await page.goto('/map')
  const svg = page.locator('.map-pane svg')
  await expect(svg.locator('.shape')).toHaveCount(108)
  for (const deltaY of [0, -240, 480]) {
    if (deltaY) await svg.dispatchEvent('wheel', { deltaY, clientX: 400, clientY: 400 })
    await page.waitForTimeout(350)
    expect(
      await svg.evaluate((el) => {
        const image = el.querySelector('image')
        const base = image.getScreenCTM()
        return (
          image.width.baseVal.value === 1880 &&
          image.height.baseVal.value === 1318 &&
          base.a === base.d &&
          [...el.querySelectorAll('.shape')].every((path) => {
            const matrix = path.getScreenCTM()
            return ['a', 'b', 'c', 'd', 'e', 'f'].every((k) => matrix[k] === base[k])
          })
        )
      })
    ).toBe(true)
  }
})
