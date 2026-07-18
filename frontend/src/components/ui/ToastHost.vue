<script setup>
/**
 * ToastHost. 渲染全局 toast 队列（见 @/utils/toast.js）。
 * 在 App.vue 挂载一次即可，点击单条可提前关闭。
 */
import { toastState, toast } from '@/utils/toast';
import { PhCheckCircle, PhWarningCircle, PhInfo } from '@phosphor-icons/vue';

const icons = {
  success: PhCheckCircle,
  error: PhWarningCircle,
  info: PhInfo
};
</script>

<template>
  <div class="toast-host" aria-live="polite">
    <TransitionGroup name="toast">
      <div
        v-for="t in toastState.toasts"
        :key="t.id"
        class="toast"
        :class="t.type"
        role="status"
        @click="toast.dismiss(t.id)"
      >
        <component :is="icons[t.type] || icons.info" :size="16" weight="fill" />
        <span class="toast-text">{{ t.message }}</span>
      </div>
    </TransitionGroup>
  </div>
</template>

<style scoped>
.toast-host {
  position: fixed;
  top: 1.25rem;
  left: 50%;
  transform: translateX(-50%);
  z-index: 20000;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 0.5rem;
  pointer-events: none;
}

.toast {
  pointer-events: auto;
  display: flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.625rem 1rem;
  border-radius: 12px;
  font-size: 0.85rem;
  max-width: min(90vw, 480px);
  cursor: pointer;
  background: rgba(24, 24, 28, 0.92);
  backdrop-filter: blur(16px);
  -webkit-backdrop-filter: blur(16px);
  border: 1px solid rgba(255, 255, 255, 0.1);
  color: rgba(255, 255, 255, 0.9);
  box-shadow: 0 12px 32px rgba(0, 0, 0, 0.45);
}

.toast.success { border-color: rgba(74, 222, 128, 0.35); color: #4ade80; }
.toast.error { border-color: rgba(248, 113, 113, 0.35); color: #f87171; }
.toast.info { border-color: rgba(220, 245, 117, 0.3); color: var(--accent); }

.toast-text {
  color: rgba(255, 255, 255, 0.85);
  word-break: break-word;
}

.toast-enter-active,
.toast-leave-active {
  transition: all 0.3s cubic-bezier(0.16, 1, 0.3, 1);
}
.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translateY(-12px) scale(0.96);
}
.toast-move {
  transition: transform 0.3s ease;
}
</style>
