import { createRouter, createWebHistory } from 'vue-router';

// Eager-load the main view since it's the landing page.
// Use dynamic import for secondary routes when they appear.
const ChatView = () => import('@/views/ChatView.vue');

const routes = [
  {
    path: '/',
    name: 'chat',
    component: ChatView,
    meta: { title: 'Atelier' }
  }
  // Future routes land here:
  // { path: '/knowledge', name: 'knowledge', component: () => import('@/views/KnowledgeView.vue') },
  // { path: '/agents',    name: 'agents',    component: () => import('@/views/AgentsView.vue') },
  // { path: '/settings',  name: 'settings',  component: () => import('@/views/SettingsView.vue') },
];

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior() {
    return { top: 0 };
  }
});

router.afterEach((to) => {
  if (to.meta?.title) document.title = to.meta.title;
});

export default router;