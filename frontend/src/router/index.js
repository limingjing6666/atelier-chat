import { createRouter, createWebHistory } from 'vue-router';
import { tokenStore } from '@/api/client';

// Eager-load the main view since it's the landing page.
// Use dynamic import for secondary routes when they appear.
const ChatView = () => import('@/views/ChatView.vue');

const routes = [
  {
    path: '/',
    name: 'chat',
    component: ChatView,
    meta: { title: 'Atelier', requiresAuth: true }
  },
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { title: '登录 - Atelier', guestOnly: true }
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/RegisterView.vue'),
    meta: { title: '注册 - Atelier', guestOnly: true }
  },
  {
    path: '/knowledge',
    name: 'knowledge',
    component: () => import('@/views/KnowledgeView.vue'),
    meta: { title: '知识库管理 - Atelier', requiresAuth: true }
  }
  // Future routes land here:
  // { path: '/agents',    name: 'agents',    component: () => import('@/views/AgentsView.vue'),    meta: { requiresAuth: true } },
  // { path: '/settings',  name: 'settings',  component: () => import('@/views/SettingsView.vue'),  meta: { requiresAuth: true } },
];

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior() {
    return { top: 0 };
  }
});

/**
 * 全局路由守卫:
 *   - requiresAuth 路由:没 token 跳 /login
 *   - guestOnly 路由(/login, /register):已登录跳 /
 *
 * 判断标准:tokenStore.get() 不为空就算已登录
 * (JWT 过期会被 client.js 的 401 处理自动跳 login)
 */
router.beforeEach((to) => {
  const hasToken = !!tokenStore.get();

  if (to.meta.requiresAuth && !hasToken) {
    return { name: 'login', query: { redirect: to.fullPath } };
  }

  if (to.meta.guestOnly && hasToken) {
    return { name: 'chat' };
  }

  return true;
});

router.afterEach((to) => {
  if (to.meta?.title) document.title = to.meta.title;
});

export default router;