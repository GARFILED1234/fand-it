import { expect } from '@playwright/test'
import { randomUUID } from 'node:crypto'

export async function useAccount(page, account) {
  if (!account) {
    const data = {username:'ui_'+randomUUID().slice(0,8), password:randomUUID()}
    const registered = await page.request.post('/api/auth/register',{data})
    expect(registered.status()).toBe(201)
    const login = await page.request.post('/api/auth/login',{data})
    expect(login.ok()).toBeTruthy()
    account = await login.json()
  }
  if (page.url()==='about:blank') await page.goto('/')
  await page.evaluate(token=>sessionStorage.setItem('fandit-token',token),account.token)
  return account
}

// Keep fixed-size layout assertions independent of previous publishing tests.
export async function seedItems(page) {
  await page.route(/\/api\/items(?:\?|$)/, async route=>{
    const url=new URL(route.request().url())
    url.searchParams.set('size','50')
    const response=await route.fetch({url:url.href})
    const data=await response.json()
    await route.fulfill({response,json:(data.items || data).filter(i=>i.id<=6)})
  })
}
