import { spawn } from 'node:child_process'
import { once } from 'node:events'
import { setTimeout as wait } from 'node:timers/promises'
import { fileURLToPath } from 'node:url'
import { createServer } from '../frontend/node_modules/vite/dist/node/index.js'

process.chdir(fileURLToPath(new URL('../frontend/',import.meta.url)))
if(process.argv.includes('--board')) process.env.VITE_BOARD_PREVIEW='1'
const base=process.argv.includes('--board')?'../target/board-preview':'..'
const java = spawn('java',['-jar',base+'/backend/target/fandit-api-0.1.0.jar','--spring.profiles.active=demo','--server.port=8080'],{stdio:'inherit'})
const exited = once(java,'exit')
let vite, stopping = false
async function stop(code) {
  if (stopping) return
  stopping = true
  process.exitCode = code
  java.kill()
  await vite?.close()
}
for (const signal of ['SIGINT','SIGTERM']) process.once(signal,()=>stop(0))
try {
  const server = await Promise.race([
    exited.then(()=>{ throw Error('Backend stopped') }),
    (async()=>{
      for(let i=0;i<90 && !stopping;i++) {
        await wait(500)
        const health = await fetch('http://127.0.0.1:8080/api/health').then(r=>r.json()).catch(()=>null)
        if (health?.status==='UP') return createServer({server:{proxy:{'/api':{target:'http://127.0.0.1:8080'}}}})
      }
      throw Error('Backend not ready')
    })()
  ])
  vite = server
  await vite.listen()
  vite.printUrls()
  if (process.argv.includes('--open')) vite.openBrowser()
  if (process.argv.includes('--smoke')) {
    const data = await fetch('http://127.0.0.1:5173/api/items/1/matches').then(r=>r.json())
    if(data[0]?.score !== 100) throw Error('Proxy smoke test failed')
    console.log('Demo proxy OK')
    await stop(0)
  }
  await exited
  await stop(1)
} catch(e) {
  if(!stopping) { console.error(e); await stop(1) }
}

