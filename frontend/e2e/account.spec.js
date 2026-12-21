import {test,expect} from '@playwright/test'

test('账号服务注册、修改资料、带图发布、改密和退出',async({page},info)=>{
  const name='student_'+Date.now()
  const password='DemoOnly_1234'
  const errors=[]
  page.on('pageerror',e=>errors.push(e.message))
  page.on('dialog',dialog=>dialog.accept())
  await page.goto('/register')
  await expect(page.getByLabel('用户名')).toBeVisible()
  await page.screenshot({path:info.outputPath('registration.png'),fullPage:true})
  await page.getByLabel('用户名').fill(name)
  await page.getByLabel('密码',{exact:true}).fill(password)
  await page.getByLabel('确认密码').fill('mismatch')
  await page.getByText('注册并登录').click()
  await expect(page.getByRole('alert')).toContainText('不一致')
  await page.getByLabel('确认密码').fill(password)
  if(!process.env.FANDIT_TEST_JAR){
    await page.getByText('以小林进入').click()
    await expect(page.getByLabel('演示身份')).toHaveText('演示 · 小林')
    return
  }
  await page.getByText('注册并登录').click()
  await expect(page).toHaveURL(/\/$/)
  await page.getByLabel('个人中心').click()
  await page.getByLabel('昵称').fill('测试同学')
  await page.getByRole('button',{name:'保存资料'}).click()
  await expect(page.getByRole('status')).toContainText('已更新')
  await page.reload()
  await expect(page.getByLabel('昵称')).toHaveValue('测试同学')
  await page.screenshot({path:info.outputPath('account.png'),fullPage:true})
  await page.getByRole('link',{name:'发布',exact:true}).click()
  const upload=page.getByLabel('物品图片')
  await upload.setInputFiles('public/campus-map.jpg')
  await expect(page.getByText(/已上传/)).toBeVisible({timeout:12000})
  const deleted=page.waitForResponse(r=>r.request().method()==='DELETE')
  await page.getByLabel('移除图片').click()
  expect((await deleted).ok()).toBeTruthy()
  await upload.setInputFiles('public/campus-map.jpg')
  await expect(page.getByText(/已上传/)).toBeVisible({timeout:12000})
  if(process.env.FANDIT_TEST_AI==='true'){
    await page.route('**/api/ai/suggestions',route=>route.abort(),{times:1})
    await page.getByText('AI 识别',{exact:true}).click()
    await expect(page.getByRole('alert')).toContainText('手动填写')
    await page.route('**/api/ai/suggestions',route=>route.fulfill({
      status:200,
      contentType:'application/json',
      body:JSON.stringify({
        available:true,
        suggestion:{title:'纸质地图',color:'绿色',categoryId:3,description:'校园导览图'},
        message:'识别完成，请核对并自行编辑'
      })
    }))
    await page.getByText('AI 识别',{exact:true}).click()
    await page.getByText('全部采纳').click()
    await expect(page.getByLabel('物品标题')).toHaveValue('纸质地图')
  }
  await page.getByLabel('物品标题').fill('校园导览图')
  await page.getByLabel('颜色',{exact:true}).fill('绿色')
  await page.getByLabel('公开描述').fill('图书馆楼梯')
  await page.getByText('发布并查看匹配').click()
  await expect(page.getByRole('heading',{name:'校园导览图'})).toBeVisible()
  await page.locator('img.uploaded').evaluate(el=>el.decode())
  if(process.env.FANDIT_TEST_JAR.includes('board-preview')){
    await page.getByRole('link',{name:'我的发布'}).click()
    await page.getByText('校园导览图',{exact:true}).click()
    await page.getByText('编辑发布').click()
    await page.getByLabel('物品标题').fill('新版校园导览图')
    await page.getByRole('button',{name:'保存修改'}).click()
    await page.getByRole('dialog').getByText('保存修改').click()
    await expect(page.getByRole('heading',{name:'新版校园导览图'})).toBeVisible()
    await page.reload()
    await expect(page.getByRole('heading',{name:'新版校园导览图'})).toBeVisible()
    await page.locator('img.uploaded').evaluate(el=>el.decode())
  }
  await page.getByLabel('个人中心').click()
  await page.getByLabel('当前密码').fill(password)
  await page.getByLabel('新密码',{exact:true}).fill(password+'9')
  await page.getByLabel('确认新密码').fill(password+'9')
  await page.getByText('更新密码').click()
  await page.getByRole('button',{name:'确认修改'}).click()
  await expect(page).toHaveURL(/login/)
  await page.getByLabel('用户名').fill(name)
  await page.getByLabel('密码',{exact:true}).fill(password+'9')
  await page.getByRole('button',{name:'登录',exact:true}).click()
  await expect(page).toHaveURL(/\/account$/)
  await page.getByText('退出登录').click()
  await page.getByRole('dialog').getByText('退出登录').click()
  await expect(page).toHaveURL(/login/)
  await expect(page.getByLabel('用户名')).toBeVisible()
  expect(errors).toEqual([])
})
