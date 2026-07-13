<script setup>
/**
 * RegisterView.
 *
 * 校验规则(前端,后端也会再校验一次):
 *   - 用户名:必填,3-20 字符,允许字母/数字/下划线/中文
 *   - 密码:必填,最少 6 位
 *   - 确认密码:必须与密码一致
 *
 * 错误显示:
 *   - 字段级:input 下方红字 + 红边框
 *   - 表单级:服务端返回的整条错误
 */
import { ref, reactive } from 'vue';
import { useRouter } from 'vue-router';
import { useAuthStore } from '@/stores/auth';

const router = useRouter();
const authStore = useAuthStore();
const { register, login } = authStore;

const form = reactive({
  userName: '',
  password: '',
  confirmPassword: ''
});

const errors = reactive({
  userName: '',
  password: '',
  confirmPassword: '',
  form: ''
});

const isLoading = ref(false);

// 用户名规则:3-20 字符,字母数字下划线,中文也行
const USERNAME_RE = /^[\w一-龥]{3,20}$/;

function validate() {
  errors.userName = '';
  errors.password = '';
  errors.confirmPassword = '';
  errors.form = '';

  let ok = true;
  if (!form.userName.trim()) {
    errors.userName = '请输入用户名';
    ok = false;
  } else if (!USERNAME_RE.test(form.userName)) {
    errors.userName = '用户名 3-20 字符,仅支持字母、数字、下划线、中文';
    ok = false;
  }
  if (!form.password) {
    errors.password = '请输入密码';
    ok = false;
  } else if (form.password.length < 6) {
    errors.password = '密码至少 6 位';
    ok = false;
  }
  if (!form.confirmPassword) {
    errors.confirmPassword = '请再次输入密码';
    ok = false;
  } else if (form.password !== form.confirmPassword) {
    errors.confirmPassword = '两次输入的密码不一致';
    ok = false;
  }
  return ok;
}

async function handleRegister(e) {
  e.preventDefault();
  if (!validate() || isLoading.value) return;

  isLoading.value = true;
  try {
    // 1. 注册
    const result = await register({
      userName: form.userName.trim(),
      password: form.password
    });

    if (!result.ok) {
      errors.form = result.error || '注册失败,请重试';
      return;
    }

    // 2. 后端注册成功返回的是 string("注册成功"),OK 状态下 data 是字符串
    // 这里我们直接尝试自动登录,成功后跳主页
    const loginResult = await login({
      userName: form.userName.trim(),
      password: form.password
    });

    if (loginResult.ok) {
      router.push('/');
    } else {
      // 注册成功但自动登录失败,跳到登录页让用户手动登录
      errors.form = '注册成功,请登录';
      setTimeout(() => router.push('/login'), 1200);
    }
  } catch (err) {
    errors.form = err.message || '注册失败,请重试';
  } finally {
    isLoading.value = false;
  }
}
</script>

<template>
  <div class="auth-page">
    <div class="auth-card">
      <div class="brand-header">
        <svg viewBox="0 0 24 24" width="28" height="28" fill="none" xmlns="http://www.w3.org/2000/svg">
          <path d="M12 2L14.8 9.2L22 12L14.8 14.8L12 22L9.2 14.8L2 12L9.2 9.2L12 2Z" fill="var(--accent)" />
        </svg>
        <span class="brand-name">atelier</span>
      </div>

      <h1 class="auth-title">创建账号</h1>
      <p class="auth-subtitle">注册以体验下一代智能对话系统</p>

      <form @submit="handleRegister" class="auth-form" novalidate>
        <div class="form-group">
          <label for="username">用户名</label>
          <input
            type="text"
            id="username"
            v-model="form.userName"
            placeholder="3-20 字符,字母/数字/下划线/中文"
            :class="{ 'has-error': errors.userName }"
            autocomplete="username"
            @input="errors.userName = ''"
          />
          <span v-if="errors.userName" class="field-error">{{ errors.userName }}</span>
        </div>

        <div class="form-group">
          <label for="password">密码</label>
          <input
            type="password"
            id="password"
            v-model="form.password"
            placeholder="至少 6 位"
            :class="{ 'has-error': errors.password }"
            autocomplete="new-password"
            @input="errors.password = ''"
          />
          <span v-if="errors.password" class="field-error">{{ errors.password }}</span>
        </div>

        <div class="form-group">
          <label for="confirmPassword">确认密码</label>
          <input
            type="password"
            id="confirmPassword"
            v-model="form.confirmPassword"
            placeholder="再次输入密码"
            :class="{ 'has-error': errors.confirmPassword }"
            autocomplete="new-password"
            @input="errors.confirmPassword = ''"
          />
          <span v-if="errors.confirmPassword" class="field-error">{{ errors.confirmPassword }}</span>
        </div>

        <div v-if="errors.form" class="form-error">{{ errors.form }}</div>

        <button type="submit" class="submit-btn" :disabled="isLoading">
          <span v-if="!isLoading">注册</span>
          <svg v-else class="spinner" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <circle cx="12" cy="12" r="10" stroke-opacity="0.25"></circle>
            <path d="M12 2a10 10 0 0 1 10 10" stroke-linecap="round"></path>
          </svg>
        </button>
      </form>

      <div class="auth-footer">
        已有账号？ <RouterLink to="/login" class="link">去登录</RouterLink>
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
  background-color: var(--bg);
  padding: 1rem;
}

.auth-card {
  width: 100%;
  max-width: 400px;
  background: var(--bg-elevated);
  border: 1px solid var(--border);
  border-radius: var(--r-lg);
  padding: 2.5rem 2rem;
  box-shadow: 0 8px 32px rgba(0, 0, 0, 0.2);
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
  color: var(--fg);
  letter-spacing: -0.02em;
}

.auth-title {
  text-align: center;
  font-size: 1.5rem;
  font-weight: 600;
  color: var(--fg);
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
  color: var(--fg-muted);
  font-weight: 500;
}

input {
  width: 100%;
  padding: 0.75rem 1rem;
  background: var(--bg);
  border: 1px solid var(--border);
  border-radius: var(--r-md);
  color: var(--fg);
  font-size: var(--fs-base);
  transition: border-color var(--t-base), box-shadow var(--t-base);
}

input::placeholder {
  color: var(--fg-subtle);
}

input:focus {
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
  color: var(--fg-muted);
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