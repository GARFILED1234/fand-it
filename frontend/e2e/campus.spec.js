import { test, expect } from '@playwright/test'

test('校园选点与区域联动，提交数字 ID', async ({page}, info) => {
  await page.goto('/publish')
  const area = page.getByLabel('地点',{exact:true})
  const launch = page.getByRole('button',{name:'地图选点'})
  const dialog = page.getByRole('dialog')
  for (const [name,id] of [['郑东图书馆',1],['梅园（学生一食堂）',2],['综合体育馆',4],
    ['正园9斋',5],['学生中心',6],['55教',3]]) {
    await launch.click()
    if(id===1) {
      await dialog.locator('svg image').evaluate(el=>{const img=new Image();img.src=el.href.baseVal;return img.decode()})
      await dialog.screenshot({path:info.outputPath('map.png')})
    }
    await dialog.getByRole('button',{name,exact:true}).click()
    await expect(area).toHaveValue(String(id))
  }
  await page.getByLabel('物品标题').fill('地图测试背包')
  await page.getByLabel('颜色').fill('灰色')
  await page.getByLabel('公开描述').fill('教学楼门口')
  const req = page.waitForRequest(r=>r.method()==='POST' && r.url().endsWith('/api/items'))
  await page.getByRole('button',{name:'发布并查看匹配'}).click()
  expect((await req).postDataJSON().locationId).toBe(3)
  await expect(page.getByRole('heading',{name:'地图测试背包'})).toBeVisible()
})

test('窄屏放大、取消和手动改选', async ({page}) => {
  await page.setViewportSize({width:375,height:770})
  await page.goto('/publish')
  const launch = page.getByRole('button',{name:'地图选点'})
  await launch.click()
  await page.getByRole('button',{name:'放大'}).click()
  await page.getByRole('button',{name:'31教',exact:true}).click()
  await launch.click()
  await page.keyboard.press('Escape')
  const area = page.getByLabel('地点',{exact:true})
  await expect(area).toHaveValue('3')
  await area.selectOption('4')
  await expect(page.getByText(/31教 · 发布时/)).toHaveCount(0)
})
