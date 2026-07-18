<script setup>
/**
 * ChatInput. Textarea + send/stop button with emoji/attachment actions.
 */
import { ref, nextTick, onMounted } from 'vue';
import { uploadSessionFile } from '@/api/sessions';
import { toast } from '@/utils/toast';
import EmojiPicker from 'vue3-emoji-picker';
import 'vue3-emoji-picker/css';

const props = defineProps({
  sessionId: { type: String, default: null },
  isStreaming: { type: Boolean, default: false },
  canSend: { type: Boolean, default: false }
});
const emit = defineEmits(['send', 'cancel']);

const text = ref('');
const taRef = ref(null);
const showEmoji = ref(false);

function onSelectEmoji(emoji) {
  const el = taRef.value;
  if (el) {
    const start = el.selectionStart;
    const end = el.selectionEnd;
    text.value = text.value.slice(0, start) + emoji.i + text.value.slice(end);
    nextTick(() => {
      el.focus();
      el.setSelectionRange(start + emoji.i.length, start + emoji.i.length);
      autoResize();
      closeEmoji();
    });
  } else {
    text.value += emoji.i;
    closeEmoji();
  }
}

function closeEmoji() {
  showEmoji.value = false;
}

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
  if ((!value && uploadedFiles.value.length === 0) || props.isStreaming) return;
  
  // 组装文件列表
  const files = uploadedFiles.value.map(f => f.name);
  emit('send', { text: value, files });
  
  text.value = '';
  uploadedFiles.value = [];
  nextTick(autoResize);
}

function onClick() {
  if (props.isStreaming) {
    emit('cancel');
  } else {
    submit();
  }
}

// ------------------- 文件上传相关 -------------------
const fileInputRef = ref(null);
const uploadedFiles = ref([]); // { name: string, status: 'uploading'|'done'|'error', id?: string }

function triggerFileSelect() {
  if (!props.sessionId) {
    toast.info('请先创建或选择一个会话');
    return;
  }
  fileInputRef.value?.click();
}

async function onFileSelected(e) {
  const files = e.target.files;
  if (!files || files.length === 0) return;
  const file = files[0];
  
  if (file.size > 20 * 1024 * 1024) {
    toast.error('文件大小不能超过 20MB');
    e.target.value = '';
    return;
  }

  const fileItem = { name: file.name, status: 'uploading' };
  uploadedFiles.value.push(fileItem);
  e.target.value = ''; // 选完清空

  try {
    const formData = new FormData();
    formData.append("file", file);
    const doc = await uploadSessionFile(props.sessionId, formData);
    fileItem.status = 'done';
    fileItem.id = doc.id;
  } catch (err) {
    console.error("上传失败:", err);
    fileItem.status = 'error';
    setTimeout(() => {
      uploadedFiles.value = uploadedFiles.value.filter(f => f !== fileItem);
    }, 3000);
  }
}
// ----------------------------------------------------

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
    <!-- 文件胶囊区域 -->
    <div class="file-chips" v-if="uploadedFiles.length > 0">
      <div v-for="(f, i) in uploadedFiles" :key="i" class="file-chip" :class="f.status">
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" style="margin-right: 4px">
          <path d="M13 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z"></path>
          <polyline points="13 2 13 9 20 9"></polyline>
        </svg>
        <span class="file-name">{{ f.name }}</span>
        <span v-if="f.status === 'uploading'" class="loading-dot"></span>
        <span v-if="f.status === 'error'" style="color: #ff4d4f; margin-left: 4px; font-size: 10px;">失败</span>
      </div>
    </div>
    
    <div class="input-wrapper">
      <div class="emoji-picker-overlay" :class="{ 'picker-visible': showEmoji }" @click="closeEmoji"></div>
      <div class="emoji-picker-container" :class="{ 'picker-visible': showEmoji }" @click.stop>
        <EmojiPicker 
          :native="true" 
          theme="dark" 
          :disable-search="true" 
          :disable-skin-tones="true" 
          :hide-group-names="true" 
          :hide-group-icons="false" 
          @select="onSelectEmoji" 
        />
      </div>

      <div class="input-container">
        <div class="input-actions-left">
        <button class="action-btn" aria-label="Emoji" @click.stop="showEmoji = !showEmoji">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <circle cx="12" cy="12" r="10"></circle>
            <path d="M8 14s1.5 2 4 2 4-2 4-2"></path>
            <line x1="9" y1="9" x2="9.01" y2="9"></line>
            <line x1="15" y1="9" x2="15.01" y2="9"></line>
          </svg>
        </button>
        <button class="action-btn" aria-label="Attach file" @click="triggerFileSelect">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M21.44 11.05l-9.19 9.19a6 6 0 0 1-8.49-8.49l9.19-9.19a4 4 0 0 1 5.66 5.66l-9.2 9.19a2 2 0 0 1-2.83-2.83l8.49-8.48"></path>
          </svg>
        </button>
        <input type="file" ref="fileInputRef" style="display: none" @change="onFileSelected" />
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
          :disabled="!isStreaming && (!canSend || (text.trim() === '' && uploadedFiles.length === 0))"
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
  </div>
</template>

<style scoped>
.input-area {
  padding: 1.5rem 1.75rem 2rem;
  background: transparent;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
}

.input-wrapper {
  position: relative;
  width: 100%;
  max-width: 980px;
}

.emoji-picker-overlay {
  position: fixed;
  top: 0; left: 0; right: 0; bottom: 0;
  z-index: 99;
  opacity: 0;
  visibility: hidden;
  pointer-events: none;
  transition: opacity 0.2s;
}
.emoji-picker-overlay.picker-visible {
  opacity: 1;
  visibility: visible;
  pointer-events: auto;
}

.emoji-picker-container {
  position: absolute;
  bottom: calc(100% + 12px);
  left: 0;
  z-index: 100;
  box-shadow: 0 12px 40px rgba(0, 0, 0, 0.4);
  border-radius: 8px;
  overflow: hidden;
  border: 1px solid rgba(255, 255, 255, 0.1);
  background: #1e1e21;
  
  opacity: 0;
  visibility: hidden;
  pointer-events: none;
  transform: translateY(10px) scale(0.95);
  transform-origin: bottom left;
  transition: all 0.2s cubic-bezier(0.16, 1, 0.3, 1);
}
.emoji-picker-container.picker-visible {
  opacity: 1;
  visibility: visible;
  pointer-events: auto;
  transform: translateY(0) scale(1);
}

.emoji-picker-container :deep(.v3-emoji-picker) {
  background: transparent;
  border: none;
}

/* Hide the bottom footer text entirely */
.emoji-picker-container :deep(.v3-footer) {
  display: none !important;
}

.file-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  width: 100%;
  max-width: 980px; /* 与输入框同宽,左对齐 */
  margin-bottom: 8px;
}

.file-chip {
  display: inline-flex;
  align-items: center;
  padding: 4px 10px;
  border-radius: 12px;
  background: var(--bg-elevated);
  border: 1px solid var(--border-strong);
  font-size: 12px;
  color: var(--fg);
}
.file-chip.uploading {
  opacity: 0.7;
}
.file-chip.done {
  border-color: rgba(var(--accent-rgb), 0.4);
  background: var(--accent-soft);
}
.file-name {
  max-width: 150px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.loading-dot {
  display: inline-block;
  width: 10px;
  height: 10px;
  border: 2px solid var(--accent);
  border-right-color: transparent;
  border-radius: 50%;
  margin-left: 6px;
  animation: spin 1s linear infinite;
}
@keyframes spin {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}

.input-container {
  width: 100%;
  display: flex;
  align-items: flex-end;
  padding: 0.75rem 1rem;
  background: rgba(30, 30, 35, 0.85);
  backdrop-filter: blur(16px);
  -webkit-backdrop-filter: blur(16px);
  border: 1px solid var(--border-strong);
  border-radius: 16px;
  box-shadow: 0 8px 32px rgba(0, 0, 0, 0.3);
  transition: border-color var(--t-base), box-shadow var(--t-base);
}

.input-container:focus-within {
  border-color: rgba(220, 245, 117, 0.45);
  box-shadow: 0 12px 40px rgba(0, 0, 0, 0.45);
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
  color: rgba(255, 255, 255, 0.4); 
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
  color: rgba(255, 255, 255, 0.3);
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