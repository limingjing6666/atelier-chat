/**
 * 全局 toast 通知。轻量响应式 store，无需 Pinia。
 *
 * 用法：
 *   import { toast } from '@/utils/toast';
 *   toast.info('请先创建或选择一个会话');
 *   toast.success('已保存');
 *   toast.error('删除失败: ' + err.message);
 *
 * ToastHost.vue（挂在 App.vue）负责渲染这里的队列。
 */
import { reactive, readonly } from 'vue';

let nextId = 1;
const state = reactive({ toasts: [] });

function dismiss(id) {
  const i = state.toasts.findIndex(t => t.id === id);
  if (i !== -1) state.toasts.splice(i, 1);
}

function push(message, type, duration = 3000) {
  const id = nextId++;
  state.toasts.push({ id, message, type });
  setTimeout(() => dismiss(id), duration);
  return id;
}

export const toast = {
  info: (message, duration) => push(message, 'info', duration),
  success: (message, duration) => push(message, 'success', duration),
  error: (message, duration) => push(message, 'error', duration),
  dismiss
};

export const toastState = readonly(state);
