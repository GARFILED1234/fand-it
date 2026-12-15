import { createApp } from 'vue'
import { createRouter, createWebHistory } from 'vue-router'
import App from './App.vue'
import Board from './views/item/Board.vue'
import './style.css'

const router = createRouter({
  history: createWebHistory(),
  scrollBehavior: (to,from,saved) => saved || (to.path===from.path ? false : { top: 0 }),
  routes: [
    { path: '/map', component: () => import('./views/CampusMapPage.vue') },
    { path: '/', component: Board },
    { path: '/mine', component: Board },
    { path: '/publish', component: () => import('./views/item/Publish.vue') },
    { path: '/items/:id', component: () => import('./views/claim/Detail.vue') },
    { path: '/messages', component: () => import('./views/message/Inbox.vue') },
    { path: '/:pathMatch(.*)*', redirect: '/' }
  ]
})
router.afterEach(to=>{
  const title={'/':'信息广场','/mine':'我的发布','/publish':'发布信息','/map':'校园地图','/messages':'我的消息'}
  document.title=(title[to.path] || '物品详情')+' · 寻迹 FandIt'
})
createApp(App).use(router).mount('#app')
