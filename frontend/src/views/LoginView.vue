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
import CurvedInput from '@/components/ui/CurvedInput.vue';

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
    <BallpitBackground 
      :followCursor="false"
      :gravity="0.03"
      :friction="0.99"
      :maxVelocity="0.05"
      :wallBounce="0.5"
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
          <CurvedInput
            v-model="form.userName"
            placeholder="请输入您的用户名"
            type="text"
            name="username"
            :showButton="false"
            :showIcon="false"
            :bend="15"
            :height="48"
            theme="dark"
            buttonColor="var(--accent)"
            backgroundColor="rgba(0, 0, 0, 0.2)"
            borderColor="rgba(255, 255, 255, 0.15)"
            placeholderColor="rgba(255, 255, 255, 0.4)"
            textColor="#ffffff"
            width="100%"
            @update:modelValue="errors.userName = ''"
          />
          <span v-if="errors.userName" class="field-error">{{ errors.userName }}</span>
        </div>

        <div class="form-group">
          <div class="password-label-row">
            <label for="password">密码</label>
            <a href="#" class="forgot-link" @click.prevent="errors.form = '演示项目,密码请回忆一下'">忘记密码?</a>
          </div>
          <CurvedInput
            v-model="form.password"
            placeholder="请输入您的密码"
            type="password"
            name="password"
            :showButton="false"
            :showIcon="false"
            :bend="15"
            :height="48"
            theme="dark"
            buttonColor="var(--accent)"
            backgroundColor="rgba(0, 0, 0, 0.2)"
            borderColor="rgba(255, 255, 255, 0.15)"
            placeholderColor="rgba(255, 255, 255, 0.4)"
            textColor="#ffffff"
            width="100%"
            @update:modelValue="errors.password = ''"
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
  background: linear-gradient(135deg, rgba(20, 20, 25, 0.6) 0%, rgba(10, 10, 15, 0.8) 100%);
  backdrop-filter: blur(24px);
  -webkit-backdrop-filter: blur(24px);
  /* Inner glass edge */
  border: 1px solid rgba(255, 255, 255, 0.15);
  border-top: 1px solid rgba(255, 255, 255, 0.25);
  border-left: 1px solid rgba(255, 255, 255, 0.2);
  border-radius: 24px;
  padding: 3rem 2.5rem;
  box-shadow: 
    0 24px 60px rgba(0, 0, 0, 0.6),
    inset 0 0 0 1px rgba(255, 255, 255, 0.05),
    0 0 80px rgba(212, 237, 49, 0.05); /* subtle ambient glow */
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
  color: rgba(255, 255, 255, 0.95);
  font-weight: 600;
  display: flex;
  align-items: center;
  gap: 0.5rem;
}

/* Neon dot next to label */
label::before {
  content: '';
  display: block;
  width: 6px;
  height: 6px;
  background: var(--accent);
  border-radius: 50%;
  box-shadow: 0 0 8px var(--accent);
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
  background: rgba(212, 237, 49, 0.1);
  box-shadow: 0 0 10px rgba(212, 237, 49, 0.2);
}

.field-error {
  color: #ff5a5f;
  font-size: 12px;
  font-weight: 500;
  margin-left: 0.25rem;
}

.form-error {
  background: rgba(255, 90, 95, 0.15);
  border: 1px solid rgba(255, 90, 95, 0.4);
  color: #ffb4b6;
  padding: 0.75rem 1rem;
  border-radius: 12px;
  font-size: var(--fs-sm);
  margin-top: -0.25rem;
  text-align: center;
  box-shadow: 0 4px 12px rgba(255, 90, 95, 0.1);
}

/* Holographic Breathing Button */
.submit-btn {
  margin-top: 1rem;
  width: 100%;
  padding: 1rem;
  background: linear-gradient(135deg, var(--accent) 0%, #b3cf22 100%);
  color: #000000;
  border-radius: 30px; /* Pill shape */
  font-size: 1.05rem;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  border: none;
  cursor: pointer;
  box-shadow: 
    0 8px 24px rgba(212, 237, 49, 0.4),
    inset 0 2px 4px rgba(255, 255, 255, 0.4);
  transition: all 0.3s cubic-bezier(0.175, 0.885, 0.32, 1.275);
  position: relative;
  overflow: hidden;
}

.submit-btn::after {
  content: '';
  position: absolute;
  top: 0; left: -100%;
  width: 50%; height: 100%;
  background: linear-gradient(90deg, transparent, rgba(255,255,255,0.4), transparent);
  transition: all 0.5s ease;
}

.submit-btn:hover:not(:disabled) {
  transform: translateY(-2px) scale(1.02);
  box-shadow: 
    0 12px 32px rgba(212, 237, 49, 0.6),
    inset 0 2px 4px rgba(255, 255, 255, 0.5);
  filter: brightness(1.1);
}

.submit-btn:hover:not(:disabled)::after {
  left: 200%;
  transition: all 0.8s ease;
}

.submit-btn:active:not(:disabled) {
  transform: translateY(2px) scale(0.98);
  box-shadow: 0 4px 12px rgba(212, 237, 49, 0.3);
}

.submit-btn:disabled {
  background: rgba(255, 255, 255, 0.1);
  color: rgba(255, 255, 255, 0.4);
  box-shadow: none;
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