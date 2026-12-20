import { createApp } from 'vue'
import { createRouter, createWebHistory } from 'vue-router'
import { watch } from 'vue'
import { actor,user,restore,boardPreview,demo } from './api'
import App from './App.vue'
import Board from './views/item/Board.vue'
import './style.css'

const router = createRouter({
  history: createWebHistory(),
  scrollBehavior: (to,from,saved) => saved || (to.path===from.path ? false : { top: 0 }),
  routes: [
    { path:'/login',component:()=>import('./views/Login.vue') },
    { path:'/register',component:()=>import('./views/Login.vue') },
    { path:'/account',meta:{login:true},component:()=>import('./views/Account.vue') },
    { path:'/items/:id/edit',meta:{login:true},component:()=>import('./views/item/Publish.vue') },
    { path: '/map', component: () => import('./views/CampusMapPage.vue') },
    { path: '/', component: Board },
    { path: '/mine', meta:{login:true}, component: Board },
    { path: '/publish', meta:{login:true}, component: () => import('./views/item/Publish.vue') },
    { path: '/items/:id', component: () => import('./views/claim/Detail.vue') },
    { path:'/claims',meta:{login:true},component:()=>import('./views/Claims.vue') },
    { path:'/admin',meta:{login:true,admin:true},component:boardPreview
      ? ()=>import('./views/Admin.vue') : ()=>import('./views/AdminUsers.vue') },
    { path:'/admin/users',meta:{login:true,admin:true},component:()=>import('./views/AdminUsers.vue') },
    { path: '/messages', meta:{login:true}, component: () => import('./views/message/Inbox.vue') },
    { path: '/:pathMatch(.*)*', redirect: '/' }
  ]
})
const ready=restore()
const loginRoute=to=>({path:'/login',query:{next:to.fullPath}})
router.beforeEach(async to=>{
  await ready
  if(to.meta.login && !actor.value) return loginRoute(to)
  if(!boardPreview && to.path==='/claims') return '/messages'
  if(!boardPreview && !demo.value && to.path.endsWith('/edit')) return '/items/'+to.params.id
  if(to.meta.admin && user.value?.role!=='ADMIN') return "/"
})
watch(actor,id=>{
  const to=router.currentRoute.value
  if(!id && to.meta.login) router.replace(loginRoute(to))
})
router.afterEach(to=>{
  const title={'/admin/users':'用户管理','/admin':'管理后台','/claims':'我的认领','/login':'登录','/register':'注册','/account':'个人中心','/':'信息广场','/mine':'我的发布','/publish':'发布信息','/map':'校园地图','/messages':'我的消息'}
  document.title=(title[to.path] || (to.params.id && to.meta.login?'编辑发布':'物品详情'))+' · 寻迹 FandIt'
})
createApp(App).use(router).mount('#app')
