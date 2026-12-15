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
    { path: '/account', meta: { login: true }, component: () => import('./views/Account.vue') },
    { path: '/admin/users', meta: { login: true, admin: true }, component: () => import('./views/AdminUsers.vue') },
    { path: '/publish', meta: { login: true }, component: () => import('./views/item/Publish.vue') },
    { path: '/items/:id', component: () => import('./views/claim/Detail.vue') },
    { path: '/messages', meta: { login: true }, component: () => import('./views/message/Inbox.vue') },
    { path: '/:pathMatch(.*)*', redirect: '/' }
  ]
})
createApp(App).use(router).mount('#app')
