import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  {
    path: '/',
    name: 'home',
    component: () => import('@/views/HomeView.vue'),
    meta: { title: '首页' }
  },
  {
    path: '/article/:id',
    name: 'article',
    component: () => import('@/views/ArticleView.vue'),
    meta: { title: '文章详情' }
  },
  {
    path: '/edit/:id',
    name: 'blogEdit',
    component: () => import('@/views/BlogEditView.vue'),
    meta: { title: '编辑博客' }
  },
  {
    path: '/author/:id',
    name: 'author',
    component: () => import('@/views/AuthorView.vue'),
    meta: { title: '作者主页' }
  },
  {
    path: '/settings',
    name: 'settings',
    component: () => import('@/views/SettingsView.vue'),
    meta: { title: '账号设置' }
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'notFound',
    component: () => import('@/views/NotFound.vue'),
    meta: { title: '404' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

export default router
