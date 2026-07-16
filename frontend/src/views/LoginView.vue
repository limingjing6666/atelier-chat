<script setup>
/**
 * LoginView.
 *
 * 改动:
 *   - 调真实 /v1/api/user/login
 *   - 前端校验:用户名非空、密码非空
 *   - 错误从 result.error 拿,显示在表单底部
 *   - loading 期间禁用按钮
 *   - 成功后 useAuth().login 内部已写 localStorage,自动跳 /
 */
import { ref, reactive } from 'vue';
import { useRouter } from 'vue-router';
import { useAuthStore } from '@/stores/auth';
import BallpitBackground from '@/components/backgrounds/BallpitBackground.vue';

const router = useRouter();
const authStore = useAuthStore();
const { login } = authStore;

const form = reactive({
  userName: '',
  password: ''
});

const errors = reactive({
  userName: '',
  password: '',
  form: ''                  // 服务端错误(用户名/密码错等)
});

const isLoading = ref(false);

function validate() {
  errors.userName = '';
  errors.password = '';
  errors.form = '';

  let ok = true;
  if (!form.userName.trim()) {
    errors.userName = '请输入用户名';
    ok = false;
  } else if (form.userName.length < 3 || form.userName.length > 20) {
    errors.userName = '用户名长度需在 3-20 个字符之间';
    ok = false;
  }
  if (!form.password) {
    errors.password = '请输入密码';
    ok = false;
  }
  return ok;
}

async function handleLogin(e) {
  e.preventDefault();
  if (!validate() || isLoading.value) return;

  isLoading.value = true;
  try {
    const result = await login({
      userName: form.userName.trim(),
      password: form.password
    });
    if (result.ok) {
      // 跳到主页(路由守卫也会兜底)
      router.push('/');
    } else {
      // 服务端返回的错误(用户名不存在 / 密码错等)
      errors.form = result.error || '登录失败,请重试';
    }
  } catch (err) {
    errors.form = err.message || '登录失败,请重试';
  } finally {
    isLoading.value = false;
  }
}
</script>

<template>
  <div class="auth-page">
    <BallpitBackground />
    <div class="auth-card">
      <div class="brand-header">
        <svg viewBox="0 0 24 24" width="28" height="28" fill="none" xmlns="http://www.w3.org/2000/svg">
          <path d="M12 2L14.8 9.2L22 12L14.8 14.8L12 22L9.2 14.8L2 12L9.2 9.2L12 2Z" fill="var(--accent)" />
        </svg>
        <span class="brand-name">atelier</span>
      </div>

      <h1 class="auth-title">欢迎回来</h1>
      <p class="auth-subtitle">登录您的账号以继续使用 Atelier 助手</p>

      <form @submit="handleLogin" class="auth-form" novalidate>
        <div class="form-group">
          <label for="username">用户名</label>
          <input
            type="text"
            id="username"
            v-model="form.userName"
            placeholder="请输入您的用户名"
            :class="{ 'has-error': errors.userName }"
            autocomplete="username"
            @input="errors.userName = ''"
          />
          <span v-if="errors.userName" class="field-error">{{ errors.userName }}</span>
        </div>

        <div class="form-group">
          <div class="password-label-row">
            <label for="password">密码</label>
            <a href="#" class="forgot-link" @click.prevent>忘记密码？</a>
          </div>
          <input
            type="password"
            id="password"
            v-model="form.password"
            placeholder="请输入您的密码"
            :class="{ 'has-error': errors.password }"
            autocomplete="current-password"
            @input="errors.password = ''"
          />
          <span v-if="errors.password" class="field-error">{{ errors.password }}</span>
        </div>

        <div v-if="errors.form" class="form-error">{{ errors.form }}</div>

        <button type="submit" class="submit-btn" :disabled="isLoading">
          <span v-if="!isLoading">登录</span>
          <svg v-else class="spinner" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <circle cx="12" cy="12" r="10" stroke-opacity="0.25"></circle>
            <path d="M12 2a10 10 0 0 1 10 10" stroke-linecap="round"></path>
          </svg>
        </button>
      </form>

      <div class="auth-footer">
        没有账号？ <RouterLink to="/register" class="link">去注册</RouterLink>
      </div>
    </div>
  </div>
</template>

<style scoped>
.auth-page {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100dvh;
  background-color: #0d0d12;
  padding: 1rem;
}

.auth-card {
  width: 100%;
  max-width: 400px;
  background: rgba(20, 20, 25, 0.4);
  backdrop-filter: blur(20px);
  -webkit-backdrop-filter: blur(20px);
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: var(--r-lg);
  padding: 2.5rem 2rem;
  box-shadow: 0 16px 40px rgba(0, 0, 0, 0.4);
  position: relative;
  z-index: 10;
}

.brand-header {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 0.5rem;
  margin-bottom: 2rem;
}

.brand-name {
  font-weight: 600;
  font-size: 1.5rem;
  color: #ffffff;
  letter-spacing: -0.02em;
}

.auth-title {
  text-align: center;
  font-size: 1.5rem;
  font-weight: 600;
  color: #ffffff;
  margin-bottom: 0.5rem;
}

.auth-subtitle {
  text-align: center;
  font-size: var(--fs-sm);
  color: var(--fg-subtle);
  margin-bottom: 2rem;
}

.auth-form {
  display: flex;
  flex-direction: column;
  gap: 1.25rem;
}

.form-group {
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
}

label {
  font-size: var(--fs-sm);
  color: rgba(255, 255, 255, 0.7);
  font-weight: 500;
}

.password-label-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.forgot-link {
  font-size: 12px;
  color: var(--accent);
  text-decoration: none;
}

.forgot-link:hover {
  text-decoration: underline;
}

input {
  width: 100%;
  padding: 0.75rem 1rem;
  background: rgba(0, 0, 0, 0.2);
  border: 1px solid rgba(255, 255, 255, 0.15);
  border-radius: var(--r-md);
  color: #ffffff;
  font-size: var(--fs-base);
  transition: border-color var(--t-base), box-shadow var(--t-base), background var(--t-base);
}

input::placeholder {
  color: rgba(255, 255, 255, 0.4);
}

input:focus {
  background: rgba(0, 0, 0, 0.4);
  border-color: var(--accent);
  box-shadow: 0 0 0 1px var(--accent);
  outline: none;
}

input.has-error {
  border-color: #ff5a5f;
}

input.has-error:focus {
  border-color: #ff5a5f;
  box-shadow: 0 0 0 1px #ff5a5f;
}

.field-error {
  color: #ff5a5f;
  font-size: 12px;
}

.form-error {
  background: rgba(255, 90, 95, 0.1);
  border: 1px solid rgba(255, 90, 95, 0.3);
  color: #ff5a5f;
  padding: 0.625rem 0.875rem;
  border-radius: var(--r-md);
  font-size: var(--fs-sm);
  margin-top: -0.25rem;
}

.submit-btn {
  margin-top: 0.5rem;
  width: 100%;
  padding: 0.75rem;
  background: var(--accent);
  color: var(--accent-fg);
  border-radius: var(--r-md);
  font-size: var(--fs-base);
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: opacity var(--t-fast);
}

.submit-btn:hover:not(:disabled) {
  opacity: 0.9;
}

.submit-btn:disabled {
  opacity: 0.7;
  cursor: not-allowed;
}

.spinner {
  width: 20px;
  height: 20px;
  animation: spin 1s linear infinite;
}

@keyframes spin {
  to { transform: rotate(360deg); }
}

.auth-footer {
  margin-top: 2rem;
  text-align: center;
  font-size: var(--fs-sm);
  color: rgba(255, 255, 255, 0.6);
}

.link {
  color: var(--accent);
  text-decoration: none;
  font-weight: 500;
}

.link:hover {
  text-decoration: underline;
}
</style>