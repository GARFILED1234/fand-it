import { test, expect } from '@playwright/test'
import { randomUUID } from 'node:crypto'

async function register(request, prefix) {
  const data={username:prefix+randomUUID().slice(0,8),password:'test-only-12345'}
  const registered=await request.post('/api/auth/register',{data})
  expect(registered.status()).toBe(201)
  const login=await request.post('/api/auth/login',{data})
  expect(login.ok()).toBeTruthy()
  const session=await login.json()
  return {...data,token:session.token,user:session.user}
}

test('认领操作遇到 409 后刷新状态，不重放写请求', async ({page,request})=>{
  const owner=await register(request,'owner_')
  const itemId=999999
  const proof='杯盖内侧有蓝色小花'
  const item={id:itemId,ownerId:owner.user.id,kind:'FOUND',title:'冲突测试耳机',categoryId:1,locationId:1,
    color:'白色',description:'图书馆阅览室测试',eventDate:'2026-12-18',status:'PENDING',hasImage:false}
  const claim={id:42,applicantId:owner.user.id+1,proof,status:'PENDING'}
  let state='pending', writes=0

  await page.route(/\/api\/items\/999999(?:\/.*)?$/, async route=>{
    const req=route.request(), path=new URL(req.url()).pathname
    if(req.method()==='POST' && path.endsWith('/claim')){
      writes++
      state='approved'
      await route.fulfill({status:409,json:{message:'申请已变化，请刷新物品详情'}})
    } else if(path.endsWith('/matches')){
      await route.fulfill({json:[]})
    } else if(path.endsWith('/claim')){
      await route.fulfill({json:{...claim,status:state==='approved'?'APPROVED':'PENDING'}})
    } else {
      await route.fulfill({json:{...item,status:state==='approved'?'APPROVED':'PENDING'}})
    }
  })

  await page.goto('/')
  await page.evaluate(token=>sessionStorage.setItem('fandit-token',token),owner.token)
  await page.goto('/items/'+itemId)
  await expect(page.getByRole('button',{name:'通过',exact:true})).toBeVisible()
  await expect(page.getByRole('button',{name:'驳回',exact:true})).toBeVisible()

  // 另一个拾取者会话先通过申请，当前页面仍保留旧状态。
  state='approved'
  await page.getByRole('button',{name:'驳回',exact:true}).click()

  await expect(page.getByRole('button',{name:'确认已线下归还',exact:true})).toBeVisible()
  await expect(page.getByText(/招领 · 待归还/)).toBeVisible()
  await expect(page.getByText('状态已变化，已刷新为最新状态，请重新核对。')).toBeVisible()
  expect(writes).toBe(1)
})

test('默认版隐藏未接入功能，联调版统计失败可重试', async ({page,request})=>{
  const login=await request.post('/api/auth/login',{data:{username:'admin',password:process.env.FANDIT_E2E_ADMIN}})
  expect(login.ok()).toBeTruthy()
  const {token}=await login.json()
  await page.goto('/')
  await page.evaluate(token=>sessionStorage.setItem('fandit-token',token),token)
  if(!process.env.FANDIT_TEST_JAR?.includes('board-preview')){
    const missing=[]
    page.on('request',r=>{ if(/\/api\/admin\/(stats|posts|moderation)/.test(r.url())) missing.push(r.url()) })
    await page.goto('/admin')
    await expect(page.getByLabel('搜索用户')).toBeVisible()
    await expect(page.getByRole('link',{name:'我的认领'})).toHaveCount(0)
    await page.goto('/claims')
    await expect(page).toHaveURL(/\/messages$/)
    expect(missing).toEqual([])
    return
  }
  await page.route('**/api/admin/stats',route=>route.fulfill({status:404,json:{message:'未找到记录或接口'}}))
  await page.goto('/admin')
  await expect(page.locator('.metrics strong')).toHaveText(['0','0','0','0','0','0'])
  await expect(page.getByText('暂时无法读取统计数据，当前显示为 0。')).toBeVisible()
  await expect(page.getByRole('button',{name:'重试'})).toBeVisible()
})
