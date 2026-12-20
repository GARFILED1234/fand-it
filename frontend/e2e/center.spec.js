import {test,expect} from '@playwright/test'
const preview=process.env.FANDIT_TEST_JAR?.includes('board-preview')
test('匹配提醒、认领待办、后台权限与统计',async({request,page})=>{
  async function login(username,password='DemoOnly_1234'){
    const data={username,password}
    if(!['admin','board_admin'].includes(username)) expect((await request.post('/api/auth/register',{data})).ok()).toBeTruthy()
    const res=await request.post('/api/auth/login',{data})
    expect(res.ok()).toBeTruthy()
    return {Authorization:'Bearer '+(await res.json()).token}
  }
  const admin=preview && process.env.FANDIT_PREVIEW_PASSWORD
    ? await login('board_admin',process.env.FANDIT_PREVIEW_PASSWORD)
    : await login('admin',process.env.FANDIT_E2E_ADMIN)
  const finder='finder_'+Date.now()
  const a=await login('owner_'+Date.now()), b=await login(finder)
  const get=async(path,headers=admin)=>(await request.get('/api/'+path,{headers})).json()
  const show=async(headers,path)=>{
    await page.goto('/')
    await page.evaluate(token=>sessionStorage.setItem('fandit-token',token),headers.Authorization.slice(7))
    await page.goto(path)
  }
  expect((await request.get('/api/admin/stats',{headers:a})).status()).toBe(403)
  const before=await get('admin/stats')
  const title='银色水壶'+Date.now()
  async function post(kind,headers){
    const res=await request.post('/api/items',{headers,data:{kind,title,categoryId:2,locationId:2,color:'银灰',description:'靠窗桌上的金属水壶',eventDate:new Date().toLocaleDateString('sv-SE')}})
    expect(res.status()).toBe(201)
    return (await res.json()).id
  }
  const lost=await post('LOST',a),found=await post('FOUND',b)
  if(preview){
    expect((await get('messages',b))[0].itemId).toBe(lost)
    const notice=(await get('messages',a))[0]
    const mark=headers=>request.put('/api/messages/'+notice.id+'/read',{headers})
    await mark(b)
    expect((await get('messages',a))[0].read).toBe(false)
    await show(a,'/messages')
    await page.getByRole('button',{name:'匹配提醒'}).click()
    await expect(page.getByText(new RegExp('可能匹配.*'+title))).toBeVisible()
    await page.getByText('标为已读').first().click()
    await expect.poll(async()=> (await get('messages',a))[0].read).toBe(true)
    await mark(a)
    expect((await get('messages',a)).filter(m=>m.itemId===found)).toHaveLength(1)
  }else{
    await show(a,'/')
  }
  const claim=async(action,headers,claimId)=>expect((await request.post('/api/items/'+found+'/claim',{headers,data:{action,claimId,proof:'杯盖内侧印有蓝色的小花图案'}})).ok()).toBeTruthy()
  await claim('APPLY',a)
  await page.getByRole('link',{name:'我的认领'}).click()
  await expect(page).toHaveURL(/\/claims$/)
  await expect(page.locator('a.feedrow').filter({hasText:title})).toBeVisible()
  await show(b,'/claims')
  await page.getByRole('button',{name:'待办'}).click()
  await expect(page).toHaveURL(/\/claims$/)
  await expect(page.locator('a.feedrow').filter({hasText:title})).toBeVisible()
  const task=(await get('my/claims?pending=true',b))[0]
  expect(task.proof).toBeUndefined()
  const moderate=(id,hidden)=>request.put('/api/admin/posts/'+id,{headers:admin,data:{hidden,reason:'验证恢复'}})
  expect((await moderate(found,true)).status()).toBe(409)
  await claim('APPROVE',b,task.id)
  expect((await get('admin/stats')).returned).toBe(before.returned)
  await claim('RETURN',b,task.id)
  expect((await get('admin/stats')).returned).toBe(before.returned+1)
  await show(admin,'/admin')
  await expect(page.getByText('寻物发布')).toBeVisible()
  await page.getByText('违规内容管理').click()
  await page.locator('.feedrow').filter({hasText:'#'+lost+' '+title}).getByText('下架',{exact:true}).click()
  await page.getByLabel('处理原因').fill('重复发布')
  await page.getByText('确认下架帖子').click()
  await expect.poll(async()=> (await get('admin/stats')).hidden).toBe(before.hidden+1)
  expect((await request.get('/api/items/'+lost)).status()).toBe(404)
  expect((await get('items?q='+encodeURIComponent(title))).total).toBe(1)
  await page.getByText('处理记录').click()
  await expect(page.getByText(/重复发布/)).toBeVisible()
  expect((await moderate(lost,false)).ok()).toBeTruthy()
  expect((await get('items/'+lost)).status).toBe('OPEN')
  if(!preview){
    const second=await post('FOUND',b)
    const apply=await request.post('/api/items/'+second+'/claim',{headers:a,data:{action:'APPLY',proof:'瓶盖有花纹'}})
    expect(apply.ok()).toBeTruthy()
    const claimId=(await get('my/claims?pending=true',b))[0].id
    const reject=await request.post('/api/items/'+second+'/claim',{headers:b,data:{action:'REJECT',claimId}})
    expect(reject.ok()).toBeTruthy()
    expect((await moderate(second,true)).status()).toBe(204)
    await show(a,'/claims')
    await expect(page.locator('.feedrow').filter({hasText:'申请 #'+claimId})).toContainText('帖子已下架')
    await expect(page.locator('a[href="/items/'+second+'"]')).toHaveCount(0)
    await show(admin,'/admin')
  }
  await page.getByText('用户管理').click()
  await page.getByLabel('搜索用户').fill(finder)
  await page.locator('.feedrow').filter({hasText:finder}).getByText('停用',{exact:true}).click()
  await page.getByLabel('处理原因').fill('联调验证')
  await page.getByText('确认停用用户').click()
  await expect(page.getByText('启用',{exact:true}).first()).toBeVisible()
})
