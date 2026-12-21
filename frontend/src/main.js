import { createApp } from 'vue'
import { createRouter, createWebHistory } from 'vue-router'
import App from './App.vue'
import Board from './views/item/Board.vue'
import './style.css'

const router = createRouter({
  history: createWebHistory(),
  strict: true, sensitive: true,
  scrollBehavior: () => ({ top: 0 }),
  routes: [
    { path: '/', component: Board },
    { path: '/publish', component: () => import('./views/item/Publish.vue') },
    { path: '/items/:id', component: () => import('./views/claim/Detail.vue') },
    { path: '/messages', component: () => import('./views/message/Inbox.vue') },
    { path: '/:pathMatch(.*)*', redirect: '/' }
  ]
})
createApp(App).use(router).mount('#app')
