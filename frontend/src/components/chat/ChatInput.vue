<script setup>
/**
 * ChatInput. Textarea + send/stop button with emoji/attachment actions.
 */
import { ref, nextTick, onMounted } from 'vue';

const props = defineProps({
  isStreaming: { type: Boolean, default: false },
  canSend: { type: Boolean, default: false }
});
const emit = defineEmits(['send', 'cancel']);

const text = ref('');
const taRef = ref(null);

function autoResize() {
  const el = taRef.value;
  if (!el) return;
  el.style.height = 'auto';
  el.style.height = Math.min(el.scrollHeight, 180) + 'px';
  el.style.overflowY = el.scrollHeight > 180 ? 'auto' : 'hidden';
}

function onKeydown(e) {
  if (e.key === 'Enter' && !e.shiftKey && !e.isComposing) {
    e.preventDefault();
    submit();
  }
}

function submit() {
  const value = text.value.trim();
  if (!value || props.isStreaming) return;
  emit('send', value);
  text.value = '';
  nextTick(autoResize);
}

function onClick() {
  if (props.isStreaming) {
    emit('cancel');
  } else {
    submit();
  }
}

defineExpose({
  focus: () => taRef.value?.focus(),
  setText: (value) => {
    text.value = value;
    nextTick(autoResize);
    nextTick(() => taRef.value?.focus());
  }
});

onMounted(() => {
  taRef.value?.focus();
});
</script>

<template>
  <div class="input-area">
    <div class="input-container">
      <div class="input-actions-left">
        <button class="action-btn" aria-label="Emoji">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <circle cx="12" cy="12" r="10"></circle>
            <path d="M8 14s1.5 2 4 2 4-2 4-2"></path>
            <line x1="9" y1="9" x2="9.01" y2="9"></line>
            <line x1="15" y1="9" x2="15.01" y2="9"></line>
          </svg>
        </button>
        <button class="action-btn" aria-label="Attach file">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M21.44 11.05l-9.19 9.19a6 6 0 0 1-8.49-8.49l9.19-9.19a4 4 0 0 1 5.66 5.66l-9.2 9.19a2 2 0 0 1-2.83-2.83l8.49-8.48"></path>
          </svg>
        </button>
      </div>

      <textarea
        ref="taRef"
        class="thin-scroll"
        v-model="text"
        @keydown="onKeydown"
        @input="autoResize"
        rows="1"
        placeholder="输入消息..."
        autocomplete="off"
        spellcheck="true"
      ></textarea>

      <div class="input-actions-right">
        <div class="footer-hint">
          Enter 发送, Shift + Enter 换行
        </div>
        <button
          class="send-btn"
          :class="{ loading: isStreaming }"
          :disabled="!isStreaming && (!canSend || text.trim() === '')"
          :aria-label="isStreaming ? 'Stop generating' : 'Send'"
          @click="onClick"
        >
          <svg v-if="isStreaming" viewBox="0 0 16 16" aria-hidden="true">
            <rect x="4" y="4" width="8" height="8" rx="1" fill="currentColor" />
          </svg>
          <svg v-else width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <line x1="22" y1="2" x2="11" y2="13"></line>
            <polygon points="22 2 15 22 11 13 2 9 22 2"></polygon>
          </svg>
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.input-area {
  padding: 1.5rem 1.75rem 2rem;
  background: transparent;
  flex-shrink: 0;
  display: flex;
  justify-content: center;
}

.input-container {
  width: 100%;
  max-width: 800px;
  background: #25262b; /* Slightly lighter dark for the input bar */
  border-radius: 16px;
  display: flex;
  align-items: flex-end;
  padding: 0.75rem 1rem;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
  transition: box-shadow var(--t-base);
}

.input-container:focus-within {
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.2), 0 0 0 1px rgba(255, 255, 255, 0.05);
}

.input-actions-left {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  padding-bottom: 0.375rem;
  margin-right: 0.75rem;
}

.action-btn {
  color: var(--fg-muted);
  display: flex;
  align-items: center;
  justify-content: center;
  transition: color var(--t-fast);
}

.action-btn:hover {
  color: var(--fg);
}

textarea {
  flex: 1;
  padding: 0.375rem 0;
  font-size: var(--fs-md);
  line-height: 1.5;
  max-height: 180px;
  min-height: 24px;
  width: 100%;
  caret-color: var(--accent);
  color: var(--fg);
  overflow-y: hidden;
}

textarea::placeholder { 
  color: var(--fg-subtle); 
}

.input-actions-right {
  display: flex;
  align-items: center;
  gap: 1rem;
  padding-bottom: 0.125rem;
  margin-left: 0.75rem;
}

.footer-hint {
  font-size: 11px;
  color: var(--fg-subtle);
  white-space: nowrap;
}

.send-btn {
  background: var(--accent);
  color: var(--accent-fg);
  width: 36px;
  height: 36px;
  border-radius: 10px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  transition: transform var(--t-fast), opacity var(--t-fast), background var(--t-base);
}

.send-btn:hover:not(:disabled) { transform: translateY(-1px); }
.send-btn:active:not(:disabled) { transform: translateY(0); }
.send-btn:disabled { opacity: 0.3; cursor: not-allowed; }
.send-btn.loading { background: var(--fg-subtle); color: #fff; }
</style>