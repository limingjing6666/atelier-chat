import { defineStore } from 'pinia';
import { ref, computed } from 'vue';
import { login as apiLogin, register as apiRegister, logout as apiLogout } from '@/api/auth';
import { tokenStore } from '@/api/client';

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
  }

  return {
    user: currentUser,
    isAuthenticated,
    login,
    register,
    logout
  };
});
