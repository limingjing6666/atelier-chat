<script setup>
import { onMounted, ref } from 'vue';
import { request } from '@/api/client';

const emit = defineEmits(['close']);
const dialog = ref(null);
const status = ref(null);
const email = ref('');
const authCode = ref('');
const busy = ref(false);
const error = ref('');

async function update(path, method, body) {
  busy.value = true;
  error.value = '';
  try {
    const result = await request('/v1/api/email/' + path, { method, body });
    if (!result.ok) {
      error.value = result.error || '操作失败，请重试';
      return;
    }
    status.value = result.data;
    email.value = result.data.email || '';
    authCode.value = '';
  } finally {
    busy.value = false;
  }
}

onMounted(() => {
  dialog.value.showModal();
  update('status', 'GET');
});
</script>

<template>
  <Teleport to="body">
    <dialog ref="dialog" class="email-dialog" aria-labelledby="email-title" @close="emit('close')">
      <header>
        <h2 id="email-title">连接邮箱</h2>
        <button type="button" class="secondary" aria-label="关闭" @click="dialog.close()">×</button>
      </header>
      <p v-if="status?.bound">当前发件邮箱：{{ status.email }}</p>
      <p v-else-if="busy && !status">正在读取邮箱状态…</p>
      <p>在 QQ 邮箱设置中开启 SMTP，生成授权码。绑定后，AI 会用这个邮箱发送你明确要求发送的邮件。</p>
      <form @submit.prevent="update('bind', 'POST', { email, authCode })">
        <label>
          QQ 邮箱地址
          <input v-model.trim="email" type="email" placeholder="name@qq.com" autocomplete="email" required>
        </label>
        <label>
          SMTP 授权码
          <input v-model.trim="authCode" type="password" autocomplete="off" required>
        </label>
        <p v-if="error" class="error" role="alert">{{ error }}</p>
        <footer>
          <button v-if="status?.bound" type="button" class="secondary" :disabled="busy"
            @click="update('bind', 'DELETE')">断开连接</button>
          <button type="submit" :disabled="busy">{{ status?.bound ? '更新连接' : '连接 QQ 邮箱' }}</button>
        </footer>
      </form>
    </dialog>
  </Teleport>
</template>

<style scoped>
.email-dialog {
  box-sizing: border-box;
  width: min(440px, calc(100% - 32px));
  max-height: calc(100% - 32px);
  margin: auto;
  padding: 24px;
  border: 1px solid var(--border-strong);
  border-radius: 16px;
  background: var(--bg-elevated);
  color: var(--fg);
}
.email-dialog::backdrop { background: rgb(0 0 0 / 50%); }
header, footer { display: flex; align-items: center; gap: 10px; }
header { justify-content: space-between; }
footer { justify-content: flex-end; margin-top: 8px; }
h2 { font-size: 1.2rem; margin: 0; }
p { line-height: 1.5; margin: 12px 0; overflow-wrap: anywhere; }
form, label { display: grid; gap: 8px; }
form { gap: 14px; }
input, button { font: inherit; border-radius: 8px; padding: 8px 12px; }
input { min-width: 0; color: inherit; background: var(--bg); border: 1px solid var(--border-strong); }
button { border: 1px solid transparent; color: var(--accent-fg); background: var(--accent); cursor: pointer; }
button.secondary { color: inherit; border-color: var(--border-strong); background: transparent; }
button:disabled { opacity: .55; cursor: default; }
.error { color: #f87171; margin: 0; }
</style>
