import { useAccount } from './session.js'
import { test, expect } from '@playwright/test'

for (const width of [360, 1280]) {
  test('菜单在可视范围内 ' + width, async ({ page }, info) => {
    test.setTimeout(45000)
    await page.setViewportSize({ width, height: 640 })
    async function check(labels) {
      for (const name of labels) {
        const button = page.getByRole('combobox', { name, exact: true })
        await button.evaluate((el) => el.scrollIntoView({ block: 'center' }))
        await button.click()
        const list = page.getByRole('listbox')
        await expect(list).toBeVisible()
        expect(
          await list.evaluate((el) => {
            const r = el.getBoundingClientRect()
            const panel = el.closest('dialog,.panel')?.getBoundingClientRect()
            return (
              r.top >= Math.max(0, panel?.top ?? 0) &&
              r.left >= 0 &&
              r.right <= innerWidth &&
              r.bottom <= Math.min(innerHeight, panel?.bottom ?? innerHeight) &&
              r.height <= 300
            )
          }),
          name
        ).toBe(true)
        if (name === '地点') {
          expect(await list.evaluate((el) => el.scrollHeight > el.clientHeight)).toBeTruthy()
          await page.screenshot({ path: info.outputPath('menu.png') })
          await button.press('End')
          await expect(list.getByRole('option').last()).toBeInViewport()
          await button.press('Home')
          await button.press('ArrowDown')
          await button.press('Enter')
          await expect(button).toHaveText('食堂')
          await button.click()
          await page.getByRole('heading').first().click()
        } else await button.press('Escape')
        await expect(list).toHaveCount(0)
      }
    }
    await useAccount(page)
    await page.goto('/')
    await check(['分类', '区域', '状态', '排序', '每页条数'])
    await page.goto('/publish')
    await check(['类型', '类别', '地点'])
  })
}
