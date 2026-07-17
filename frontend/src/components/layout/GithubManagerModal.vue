<script setup>
/**
 * GitHub Token 绑定模态框。
 * 用户在此粘贴 Fine-grained PAT,后端加密入库。
 * 绑定后,AI 即可通过 GitHub 工具(查仓库/Issue/PR/Star 等)代为操作。
 */
import { ref, onMounted } from 'vue';
import { getStatus, bindToken, unbindToken, testToken } from '@/api/github';
import { PhX,PhGithubLogo,PhFloppyDisk,PhTrash,PhSealCheck,PhWarning,PhSparkle } from '@phosphor-icons/vue';

const emit = defineEmits(['close']);

const status = ref(null);          // {bound, githubLogin, enabled, createTime, lastCheckTime}
const tokenInput = ref('');        // 用户输入的 Token
const isBinding = ref(false);
const isTesting = ref(false);
const isUnbinding = ref(false);
const message = ref(null);         // {type: 'success'|'error', text}
const testProfile = ref('');       // 测试返回的 GitHub 资料

async function loadStatus() {
  try {
    status.value = await getStatus();
  } catch (e) {
    message.value = { type: 'error', text: '查询状态失败: ' + e.message };
  }
}

onMounted(loadStatus);

async function onBind() {
  if (!tokenInput.value.trim()) {
    message.value = { type: 'error', text: '请输入 GitHub Token' };
    return;
  }
  isBinding.value = true;
  message.value = null;
  testProfile.value = '';
  try {
    const r = await bindToken(tokenInput.value.trim());
    message.value = { type: 'success', text: `绑定成功!GitHub 账号: ${r.githubLogin}` };
    tokenInput.value = '';
    await loadStatus();
  } catch (e) {
    message.value = { type: 'error', text: e.message };
  } finally {
    isBinding.value = false;
  }
}

async function onTest() {
  isTesting.value = true;
  message.value = null;
  testProfile.value = '';
  try {
    const r = await testToken();
    if (r.success) {
      message.value = { type: 'success', text: 'Token 可用' };
      testProfile.value = r.profile;
    } else {
      message.value = { type: 'error', text: r.message };
    }
  } catch (e) {
    message.value = { type: 'error', text: e.message };
  } finally {
    isTesting.value = false;
  }
}

async function onUnbind() {
  if (!confirm('确定要解绑 GitHub Token 吗?解绑后 AI 将无法再操作你的 GitHub。')) return;
  isUnbinding.value = true;
  message.value = null;
  testProfile.value = '';
  try {
    await unbindToken();
    message.value = { type: 'success', text: '已解绑' };
    await loadStatus();
  } catch (e) {
    message.value = { type: 'error', text: e.message };
  } finally {
    isUnbinding.value = false;
  }
}

function formatTime(iso) {
  if (!iso) return '';
  try {
    return new Date(iso).toLocaleString('zh-CN');
  } catch {
    return iso;
  }
}
</script>

<template>
  <div class="modal-overlay" @click.self="emit('close')">
    <div class="modal-content">
      <div class="modal-header">
        <h2><PhGithubLogo :size="20" weight="fill" /> GitHub 接入管理</h2>
        <button class="close-btn" @click="emit('close')">
          <PhX :size="20" />
        </button>
      </div>

      <div class="modal-body">
        <!-- 当前状态卡片 -->
        <div class="status-card" :class="status?.bound ? (status.enabled ? 'ok' : 'warn') : 'none'">
          <template v-if="!status">
            <div class="status-text">加载中...</div>
          </template>
          <template v-else-if="status.bound">
            <div class="status-icon"><PhSealCheck :size="22" weight="fill" /></div>
            <div class="status-info">
              <div class="status-title">
                已绑定 <strong>{{ status.githubLogin }}</strong>
                <span v-if="status.enabled === false" class="badge warn">已失效</span>
              </div>
              <div class="status-meta">
                绑定时间: {{ formatTime(status.createTime) }}
                <span v-if="status.lastCheckTime"> · 最近校验: {{ formatTime(status.lastCheckTime) }}</span>
              </div>
            </div>
          </template>
          <template v-else>
            <div class="status-icon"><PhWarning :size="22" weight="fill" /></div>
            <div class="status-info">
              <div class="status-title">尚未绑定 GitHub Token</div>
              <div class="status-meta">绑定后 AI 可代你管理仓库、Issue、PR 等</div>
            </div>
          </template>
        </div>

        <!-- 操作区 -->
        <div class="action-area">
          <div class="form-group">
            <label>Fine-grained Personal Access Token</label>
            <input
              type="password"
              v-model="tokenInput"
              placeholder="github_pat_xxxxxxxxxxxx 或 ghp_xxxxxxxxxxxx"
              autocomplete="off"
            />
            <div class="hint">
              在 GitHub → Settings → Developer settings → Fine-grained personal access tokens 生成,
              建议勾选权限:<code>Contents</code>(只读)、<code>Issues</code>(读写)、
              <code>Pull requests</code>(读写)、<code>Metadata</code>(只读)。
            </div>
          </div>

          <div class="btn-row">
            <button class="btn primary" @click="onBind" :disabled="isBinding">
              <PhFloppyDisk :size="16" />
              {{ isBinding ? '绑定中...' : (status?.bound ? '更新 Token' : '绑定') }}
            </button>
            <button class="btn" @click="onTest" :disabled="isTesting || !status?.bound">
              <PhSparkle :size="16" />
              {{ isTesting ? '测试中...' : '测试可用性' }}
            </button>
            <button class="btn danger" @click="onUnbind" :disabled="isUnbinding || !status?.bound">
              <PhTrash :size="16" />
              解绑
            </button>
          </div>

          <!-- 消息提示 -->
          <div v-if="message" class="message" :class="message.type">
            {{ message.text }}
          </div>

          <!-- 测试返回的资料 -->
          <div v-if="testProfile" class="profile-output">
            <pre>{{ testProfile }}</pre>
          </div>
        </div>

        <!-- 安全说明 -->
        <div class="security-note">
          <PhSealCheck :size="14" />
          <span>Token 使用 AES-GCM 加密后存入数据库,明文仅在调用时解密,不会出现在日志中。</span>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.modal-overlay {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.6);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 1000;
  backdrop-filter: blur(16px);
  -webkit-backdrop-filter: blur(16px);
  animation: fadeIn 0.3s ease;
}
@keyframes fadeIn { from { opacity: 0; } to { opacity: 1; } }

.modal-content {
  width: 90vw;
  max-width: 560px;
  max-height: 86vh;
  background: rgba(25, 25, 30, 0.85);
  backdrop-filter: blur(24px);
  -webkit-backdrop-filter: blur(24px);
  border: 1px solid rgba(255, 255, 255, 0.08);
  border-radius: 20px;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  box-shadow: 0 24px 48px rgba(0,0,0,0.5), inset 0 1px 0 rgba(255,255,255,0.05);
  animation: modalSlideUp 0.4s cubic-bezier(0.16, 1, 0.3, 1);
  color: #fff;
  font-family: var(--font-sans);
}
@keyframes modalSlideUp {
  from { opacity: 0; transform: translateY(20px) scale(0.98); }
  to { opacity: 1; transform: translateY(0) scale(1); }
}

.modal-header {
  padding: 1.25rem 1.75rem;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: rgba(0, 0, 0, 0.2);
}
.modal-header h2 {
  margin: 0;
  font-size: 1.05rem;
  font-weight: 600;
  letter-spacing: -0.01em;
  display: flex;
  align-items: center;
  gap: 0.5rem;
}
.close-btn {
  background: transparent;
  border: none;
  color: rgba(255, 255, 255, 0.5);
  cursor: pointer;
  padding: 0.5rem;
  border-radius: 8px;
  transition: all 0.2s ease;
  display: flex;
  align-items: center;
  justify-content: center;
}
.close-btn:hover { background: rgba(255, 255, 255, 0.1); color: #fff; }

.modal-body {
  padding: 1.5rem 1.75rem;
  display: flex;
  flex-direction: column;
  gap: 1.25rem;
  overflow-y: auto;
}

/* 状态卡片 */
.status-card {
  display: flex;
  align-items: center;
  gap: 0.875rem;
  padding: 1rem 1.125rem;
  border-radius: 14px;
  border: 1px solid;
}
.status-card.ok {
  background: rgba(34, 197, 94, 0.08);
  border-color: rgba(34, 197, 94, 0.25);
  color: #4ade80;
}
.status-card.warn {
  background: rgba(245, 158, 11, 0.08);
  border-color: rgba(245, 158, 11, 0.25);
  color: #fbbf24;
}
.status-card.none {
  background: rgba(255, 255, 255, 0.04);
  border-color: rgba(255, 255, 255, 0.1);
  color: rgba(255, 255, 255, 0.6);
}
.status-icon { flex-shrink: 0; display: flex; }
.status-info { flex: 1; min-width: 0; }
.status-title { font-size: 0.9rem; font-weight: 500; color: #fff; }
.status-title strong { color: var(--accent); }
.status-meta { font-size: 0.75rem; color: rgba(255, 255, 255, 0.5); margin-top: 0.25rem; }

.badge {
  display: inline-block;
  font-size: 0.7rem;
  padding: 1px 8px;
  border-radius: 999px;
  margin-left: 0.5rem;
  vertical-align: middle;
}
.badge.warn { background: rgba(245, 158, 11, 0.2); color: #fbbf24; }

/* 操作区 */
.action-area { display: flex; flex-direction: column; gap: 1rem; }

.form-group { display: flex; flex-direction: column; gap: 0.5rem; }
.form-group label {
  font-size: 0.85rem;
  color: rgba(255, 255, 255, 0.7);
  font-weight: 500;
}
.form-group input {
  background: rgba(0, 0, 0, 0.3);
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: 12px;
  padding: 0.875rem 1rem;
  color: #fff;
  font-family: var(--font-mono), monospace;
  font-size: 0.85rem;
  outline: none;
  transition: all 0.3s;
}
.form-group input::placeholder { color: rgba(255, 255, 255, 0.25); }
.form-group input:focus {
  border-color: rgba(220, 245, 117, 0.5);
  background: rgba(0, 0, 0, 0.5);
  box-shadow: 0 0 0 2px rgba(220, 245, 117, 0.1);
}

.hint {
  font-size: 0.75rem;
  color: rgba(255, 255, 255, 0.45);
  line-height: 1.6;
}
.hint code {
  background: rgba(255, 255, 255, 0.08);
  padding: 1px 6px;
  border-radius: 4px;
  font-family: var(--font-mono), monospace;
  color: var(--accent);
}

.btn-row { display: flex; gap: 0.625rem; flex-wrap: wrap; }
.btn {
  display: flex;
  align-items: center;
  gap: 0.375rem;
  background: transparent;
  color: rgba(255, 255, 255, 0.8);
  border: 1px solid rgba(255, 255, 255, 0.15);
  padding: 0.625rem 1rem;
  border-radius: 10px;
  font-size: 0.85rem;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.25s;
}
.btn:hover:not(:disabled) {
  background: rgba(255, 255, 255, 0.06);
  border-color: rgba(255, 255, 255, 0.3);
  color: #fff;
}
.btn:disabled { opacity: 0.4; cursor: not-allowed; }
.btn.primary {
  background: var(--accent);
  color: var(--accent-fg);
  border-color: var(--accent);
  box-shadow: 0 4px 16px rgba(220, 245, 117, 0.25);
}
.btn.primary:hover:not(:disabled) {
  transform: translateY(-1px);
  box-shadow: 0 6px 22px rgba(220, 245, 117, 0.35);
  background: var(--accent);
  color: var(--accent-fg);
}
.btn.danger { color: #f87171; border-color: rgba(248, 113, 113, 0.3); }
.btn.danger:hover:not(:disabled) {
  background: rgba(248, 113, 113, 0.1);
  border-color: rgba(248, 113, 113, 0.5);
  color: #fca5a5;
}

.message {
  font-size: 0.85rem;
  padding: 0.75rem 1rem;
  border-radius: 10px;
  border: 1px solid;
}
.message.success {
  background: rgba(34, 197, 94, 0.08);
  border-color: rgba(34, 197, 94, 0.25);
  color: #4ade80;
}
.message.error {
  background: rgba(248, 113, 113, 0.08);
  border-color: rgba(248, 113, 113, 0.25);
  color: #f87171;
}

.profile-output {
  background: rgba(0, 0, 0, 0.35);
  border: 1px solid rgba(255, 255, 255, 0.08);
  border-radius: 10px;
  padding: 1rem;
  overflow-x: auto;
}
.profile-output pre {
  margin: 0;
  font-family: var(--font-mono), monospace;
  font-size: 0.78rem;
  color: rgba(255, 255, 255, 0.85);
  white-space: pre-wrap;
  word-break: break-all;
  line-height: 1.6;
}

.security-note {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  font-size: 0.72rem;
  color: rgba(255, 255, 255, 0.4);
  padding: 0.625rem 0.75rem;
  background: rgba(255, 255, 255, 0.02);
  border-radius: 8px;
}
</style>
