import { existsSync, readFileSync, readdirSync } from 'node:fs'
import { join, resolve, dirname } from 'node:path'
import { fileURLToPath } from 'node:url'
import assert from 'node:assert/strict'

const root = fileURLToPath(new URL('../', import.meta.url))
const docs = join(root, 'docs')
const files = [join(root, 'README.md'), ...readdirSync(docs, { recursive:true })
  .filter(f=>f.endsWith('.md')).map(f=>join(docs,f))]
let links = 0
for(const file of files) {
  const md = readFileSync(file,'utf8')
  for(const [,target] of md.matchAll(/\]\(([^)]+)\)/g)) {
    if (/^https?:/.test(target)) continue
    assert(existsSync(resolve(dirname(file),target)),file+' -> '+target)
    links++
  }
  assert.equal((md.match(/^```/gm)||[]).length%2,0,file)
}
const raw = readFileSync(join(docs,'openapi.json'),'utf8')
const api = JSON.parse(raw)
for(const [,name] of raw.matchAll(/"\$ref":\s*"#\/components\/schemas\/(\w+)"/g)) {
  assert(Object.hasOwn(api.components.schemas,name),name)
}
const operations = Object.values(api.paths).flatMap(path=>Object.keys(path).filter(k=>['post','get','put','patch','delete'].includes(k)))
assert.equal(operations.length,31)
for (const [path,method] of [
  ['/items/{id}','patch'], ['/my/claims','get'], ['/admin/posts','get'], ['/admin/posts/{id}','put'],
  ['/admin/moderation','get'], ['/admin/stats','get'],
  ['/ai/suggestions','post'], ['/users/me','get'], ['/users/me','put'], ['/users/me/password','put'],
  ['/admin/users','get'], ['/admin/users/{id}','get'],
  ['/admin/users/{id}/status','put'], ['/admin/users/{id}/logs','get'],
  ['/files/upload','post'], ['/files/{id}','get'], ['/files/{id}','delete'],
  ['/auth/me','get'], ['/auth/logout','post'], ['/admin/me','get'], ['/messages','get'],
  ['/items/{id}/claim','get'], ['/items/{id}/claim','post'], ['/items','post']
]) {
  assert.deepEqual(api.paths[path][method].security,[{BearerAuth:[]}])
}
console.log(files.length+' Markdown files, '+links+' links, '+operations.length+' operations; references OK')
