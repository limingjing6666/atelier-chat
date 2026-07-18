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
    <!-- 背景退居二线：少量、深色、慢速，只保留品牌质感不抢戏 -->
    <BallpitBackground
      :count="70"
      :colors="[0x242424, 0x36451c, 0xdcf575, 0x1c1c1c]"
      :followCursor="false"
      :gravity="0.03"
      :friction="0.99"
      :maxVelocity="0.05"
      :wallBounce="0.5"
      :minSize="0.4"
      :maxSize="0.85"
    />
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
            id="username"
            class="auth-input"
            v-model="form.userName"
            placeholder="请输入您的用户名"
            type="text"
            name="username"
            autocomplete="username"
            @input="errors.userName = ''"
          />
          <span v-if="errors.userName" class="field-error">{{ errors.userName }}</span>
        </div>

        <div class="form-group">
          <div class="password-label-row">
            <label for="password">密码</label>
            <a href="#" class="forgot-link" @click.prevent="errors.form = '演示项目,密码请回忆一下'">忘记密码?</a>
          </div>
          <input
            id="password"
            class="auth-input"
            v-model="form.password"
            placeholder="请输入您的密码"
            type="password"
            name="password"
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
  background-color: transparent; /* Assuming BallpitBackground handles the visual */
  padding: 1rem;
}

@keyframes floatUp {
  0% { opacity: 0; transform: translateY(30px); }
  100% { opacity: 1; transform: translateY(0); }
}

@keyframes fadeScale {
  0% { opacity: 0; transform: scale(0.95); }
  100% { opacity: 1; transform: scale(1); }
}

.auth-card {
  width: 100%;
  max-width: 420px;
  background: rgba(14, 14, 17, 0.82);
  backdrop-filter: blur(24px);
  -webkit-backdrop-filter: blur(24px);
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: 24px;
  padding: 3rem 2.5rem;
  box-shadow: 0 24px 60px rgba(0, 0, 0, 0.55);
  position: relative;
  z-index: 10;
  animation: floatUp 0.8s cubic-bezier(0.16, 1, 0.3, 1) forwards;
}

/* Staggered entrance for form elements */
.brand-header, .auth-title, .auth-subtitle, .auth-form > *, .auth-footer {
  opacity: 0;
  animation: fadeScale 0.6s cubic-bezier(0.16, 1, 0.3, 1) forwards;
}
.brand-header { animation-delay: 0.1s; }
.auth-title { animation-delay: 0.2s; }
.auth-subtitle { animation-delay: 0.3s; }
.form-group:nth-child(1) { animation-delay: 0.4s; }
.form-group:nth-child(2) { animation-delay: 0.5s; }
.submit-btn { animation-delay: 0.6s; }
.auth-footer { animation-delay: 0.7s; }

.brand-header {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 0.75rem;
  margin-bottom: 2rem;
}

.brand-name {
  font-weight: 700;
  font-size: 1.75rem;
  color: #ffffff;
  letter-spacing: -0.02em;
  text-shadow: 0 2px 10px rgba(0, 0, 0, 0.5);
}

.auth-title {
  text-align: center;
  font-size: 1.75rem;
  font-weight: 700;
  color: #ffffff;
  margin-bottom: 0.5rem;
  text-shadow: 0 2px 10px rgba(0, 0, 0, 0.5);
}

.auth-subtitle {
  text-align: center;
  font-size: var(--fs-sm);
  color: rgba(255, 255, 255, 0.85);
  margin-bottom: 2.5rem;
}

.auth-form {
  display: flex;
  flex-direction: column;
  gap: 1.5rem;
}

.form-group {
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
}

label {
  font-size: 0.875rem;
  color: rgba(255, 255, 255, 0.85);
  font-weight: 500;
}

.auth-input {
  width: 100%;
  height: 48px;
  padding: 0 1rem;
  background: rgba(0, 0, 0, 0.3);
  border: 1px solid rgba(255, 255, 255, 0.12);
  border-radius: 12px;
  color: #fff;
  font-size: 0.95rem;
  transition: border-color 0.2s ease, background 0.2s ease;
}

.auth-input::placeholder {
  color: rgba(255, 255, 255, 0.35);
}

.auth-input:focus {
  border-color: rgba(220, 245, 117, 0.5);
  background: rgba(0, 0, 0, 0.45);
}

.password-label-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.forgot-link {
  font-size: 0.75rem;
  color: var(--accent);
  text-decoration: none;
  font-weight: 500;
  transition: all 0.2s ease;
  padding: 0.25rem 0.5rem;
  border-radius: 4px;
}

.forgot-link:hover {
  color: #e6ff7a;
}

.field-error {
  color: #ff5a5f;
  font-size: 12px;
  font-weight: 500;
  margin-left: 0.25rem;
}

.form-error {
  background: rgba(255, 90, 95, 0.12);
  border: 1px solid rgba(255, 90, 95, 0.35);
  color: #ffb4b6;
  padding: 0.75rem 1rem;
  border-radius: 12px;
  font-size: var(--fs-sm);
  margin-top: -0.25rem;
  text-align: center;
}

.submit-btn {
  margin-top: 1rem;
  width: 100%;
  padding: 1rem;
  background: var(--accent);
  color: var(--accent-fg);
  border-radius: 12px;
  font-size: 1rem;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
  border: none;
  cursor: pointer;
  transition: background 0.2s ease, transform 0.15s ease;
}

.submit-btn:hover:not(:disabled) {
  background: #e6ff7a;
}

.submit-btn:active:not(:disabled) {
  transform: translateY(1px);
}

.submit-btn:disabled {
  background: rgba(255, 255, 255, 0.1);
  color: rgba(255, 255, 255, 0.4);
  cursor: not-allowed;
}

.spinner {
  width: 22px;
  height: 22px;
  animation: spin 1s linear infinite;
}

@keyframes spin {
  to { transform: rotate(360deg); }
}

.auth-footer {
  margin-top: 2.5rem;
  text-align: center;
  font-size: 0.9rem;
  color: rgba(255, 255, 255, 0.85);
}

.link {
  color: var(--accent);
  text-decoration: none;
  font-weight: 600;
  position: relative;
  padding-bottom: 2px;
}

.link::after {
  content: '';
  position: absolute;
  left: 0; bottom: 0;
  width: 100%; height: 2px;
  background: var(--accent);
  transform: scaleX(0);
  transform-origin: right;
  transition: transform 0.3s ease;
}

.link:hover::after {
  transform: scaleX(1);
  transform-origin: left;
}
</style>