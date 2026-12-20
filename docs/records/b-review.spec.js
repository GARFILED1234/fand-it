import {test,expect} from '@playwright/test'
import {randomUUID} from 'node:crypto'
async function login(page,request,admin=false){
  const data=admin?{username:'admin',password:process.env.FANDIT_E2E_ADMIN}:{username:'check_'+randomUUID().slice(0,8),password:'Review_2026_A'}
  if(!admin)expect((await request.post('/api/auth/register',{data})).status()).toBe(201)
  const r=await request.post('/api/auth/login',{data})
  expect(r.ok()).toBeTruthy()
  const {token}=await r.json()
  await page.goto('/')
  await page.evaluate(t=>sessionStorage.setItem('fandit-token',t),token)
  return {Authorization:'Bearer '+token}
}
test('公共入口、访客回跳、普通用户与管理员',async({page,request})=>{
  for(const route of ['/','/map','/items/1']){
    await page.goto(route)
    await expect(page).toHaveURL(u=>u.pathname===route)
    await expect(page.locator('h1,h2').first()).toBeVisible()
  }
  for(const route of ['/claims','/messages','/admin','/admin/users','/publish']){
    await page.goto(route)
    await expect(page).toHaveURL(u=>u.pathname==='/login'&&u.searchParams.get('next')===route)
  }
  await login(page,request)
  for(const route of ['/admin','/admin/users']){
    await page.goto(route)
    await expect(page).toHaveURL(/\/$/)
  }
  await page.getByRole('link',{name:'消息'}).click()
  await expect(page.getByText('暂无认领动态')).toBeVisible()
  const response=page.waitForResponse(r=>r.url().includes('/api/my/claims'))
  await page.getByRole('link',{name:'我的认领'}).click()
  console.log('claims', (await response).status())
  await login(page,request,true)
  for(const route of ['/admin','/admin/users']){
    await page.goto(route)
    await expect(page).toHaveURL(u=>u.pathname===route)
    await expect(page.locator('h1,h2').first()).toBeVisible()
  }
})
async function form(page,request){
  await login(page,request)
  await page.goto('/publish?region=library')
  await page.getByLabel('物品图片').setInputFiles('public/campus-map.jpg')
  await expect(page.getByText(/已上传/)).toBeVisible()
  return page.getByRole('button',{name:'AI 识别',exact:true})
}
test('拒绝无请求、确认后逐项采纳与忽略',async({page,request})=>{
  const button=await form(page,request)
  const payloads=[]
  await page.route('**/api/ai/suggestions',r=>{
    payloads.push(r.request().postDataJSON())
    return r.fulfill({json:{available:true,suggestion:{title:'水杯',color:'蓝色',categoryId:2,description:'蓝色杯盖'}}})
  })
  page.once('dialog',d=>d.dismiss())
  await button.click()
  await expect(button).toBeEnabled()
  expect(payloads).toHaveLength(0)
  page.on('dialog',d=>d.accept())
  await button.click()
  await page.getByRole('button',{name:'采纳',exact:true}).first().click()
  expect(payloads).toEqual([{imageId:expect.any(String),consent:true}])
  await expect(page.getByLabel('物品标题')).toHaveValue('水杯')
  await page.getByText('忽略',{exact:true}).click()
  await page.getByLabel('物品标题').fill('手动修改')
  await expect(page.getByText('识别建议',{exact:true})).toHaveCount(0)
})
test('检查全部采纳与地点前缀',async({page,request})=>{
  const button=await form(page,request)
  await page.getByLabel('物品标题').fill('手动标题')
  await page.route('**/api/ai/suggestions',r=>r.fulfill({json:{available:true,suggestion:{title:'建议标题',description:'蓝'.repeat(300)}}}))
  page.on('dialog',d=>d.accept())
  await button.click()
  await page.getByText('全部采纳').click()
  console.log('adopt',await page.getByLabel('物品标题').inputValue(),await page.getByLabel('公开描述').evaluate(el=>[el.value.length,el.maxLength]))
})
test('检查12秒超时与异常手填',async({page,request})=>{
  const button=await form(page,request)
  await page.route('**/api/ai/suggestions',async r=>{
    await new Promise(resolve=>setTimeout(resolve,14500))
    await r.fulfill({json:{available:false}}).catch(()=>{})
  })
  page.on('dialog',d=>d.accept())
  await button.click()
  await page.waitForTimeout(13000)
  console.log('after13s',await page.getByText('识别中…',{exact:true}).isVisible())
  await expect(page.getByText(/未取得识别结果/)).toBeVisible()
  await page.getByLabel('物品标题').fill('手填成功')
  await expect(page.getByLabel('物品标题')).toHaveValue('手填成功')
})
test('实际接口拒绝未授权、跨用户和未启用模型',async({page,request})=>{
  const own=await login(page,request)
  const other=await login(page,request)
  const fs=await import('node:fs')
  const upload=await request.post('/api/files/upload',{headers:own,multipart:{file:fs.createReadStream('public/campus-map.jpg')}})
  expect(upload.ok()).toBeTruthy()
  const {id}=await upload.json()
  const ask=(headers,consent)=>request.post('/api/ai/suggestions',{headers,data:{imageId:id,consent}})
  expect((await ask(own,false)).status()).toBe(400)
  expect((await ask(other,true)).status()).toBe(404)
  expect((await (await ask(own,true)).json()).available).toBe(false)
})
for(const mode of ['非法分类','损坏图片','拒绝授权','请求超时']){
  test(mode+'后手填并发布',async({page,request})=>{
    if(mode==='损坏图片'){
      await login(page,request)
      await page.goto('/publish?region=library')
      await page.getByLabel('物品图片').setInputFiles({name:'bad.jpg',mimeType:'image/jpeg',buffer:Buffer.from('broken')})
      await expect(page.getByText(/图片无法读取/)).toBeVisible()
    }else{
      const b=await form(page,request)
      await page.route('**/api/ai/suggestions',r=>mode==='请求超时'?r.abort('timedout'):r.fulfill({json:{available:true,suggestion:{categoryId:99}}}))
      page.once('dialog',d=>mode==='拒绝授权'?d.dismiss():d.accept())
      await b.click()
      if(mode!=='拒绝授权')await expect(page.getByText(/未取得识别结果/)).toBeVisible()
    }
    await page.getByLabel('物品标题').fill('手填测试'+mode)
    await page.getByLabel('颜色',{exact:true}).fill('绿色')
    await page.getByLabel('公开描述').fill('图书馆测试')
    const posted=page.waitForResponse(r=>r.url().endsWith('/api/items')&&r.request().method()==='POST',{timeout:8000})
    await page.getByRole('button',{name:'发布并查看匹配'}).click()
    const response=await posted
    expect(response.status()).toBe(201)
    expect(!!response.request().postDataJSON().imageId).toBe(mode!=='损坏图片')
  })
}
