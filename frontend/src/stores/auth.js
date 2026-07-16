import { defineStore } from 'pinia';
import { ref, computed } from 'vue';
import { login as apiLogin, register as apiRegister, logout as apiLogout } from '@/api/auth';
import { tokenStore } from '@/api/client';
import { useChatStore } from '@/stores/chat';

function loadUser() {
  const name = tokenStore.getUsername();
  return name ? { userName: name } : null;
}

export const useAuthStore = defineStore('auth', () => {
  const currentUser = ref(loadUser());
  const isAuthenticated = computed(() => !!tokenStore.get() && !!currentUser.value);

  function setUser(user) {
    currentUser.value = user;
  }

  async function login(creds) {
    // 登录前强制清理可能残留的旧聊天状态
    useChatStore().clearState();
    const result = await apiLogin(creds);
    if (result.ok && result.data && result.data.userName) {
      setUser({ userName: result.data.userName });
    }
    return result;
  }

  async function register(creds) {
    return apiRegister(creds);
  }

  function logout() {
    apiLogout();
    setUser(null);
    // 同步清理聊天状态，防止动态引入导致的竞态条件或未执行
    useChatStore().clearState();
  }

  return {
    user: currentUser,
    isAuthenticated,
    login,
    register,
    logout
  };
});
