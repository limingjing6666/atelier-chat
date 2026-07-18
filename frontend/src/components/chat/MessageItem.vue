<script setup>
/**
 * MessageItem. A single chat message with avatar.
 *
 * 关键性能/视觉决定:
 *   - 流式过程(message.streaming=true):显示原文 + cursor,
 *     每个字符即时显示,不跑 markdown 解析。
 *   - 流结束:切到 markdown 渲染,一次性 parse + sanitize + v-html,
 *     之后不再重渲染。
 *
 * 这样避免了"每个 token 都跑一遍 marked.parse + DOMPurify"的性能坑,
 * 也避免了"半截 markdown 渲染闪烁"的视觉问题。
 */
import { computed } from 'vue';
import { renderMarkdown } from '@/utils/markdown';
import { toast } from '@/utils/toast';
import ClockWidget from './ClockWidget.vue';
import WeatherWidget from './WeatherWidget.vue';
import WordWidget from './WordWidget.vue';

/** Base64 → UTF-8 字符串(替代废弃的 escape/atob 组合) */
function decodeB64(b64) {
  const bytes = Uint8Array.from(atob(b64), ch => ch.charCodeAt(0));
  return new TextDecoder('utf-8').decode(bytes);
}

const props = defineProps({
  message: { type: Object, required: true }
});

const emit = defineEmits(['preview']);

// 核心：拦截与解析大模型下发的 Generative UI 占位符
const parsedContent = computed(() => {
  let text = props.message.content || '';
  const widgets = [];
  
  // 正则提取完整的 [UI:Type:arg1|arg2...] 标签
  const regex = /\[UI:(\w+):(.*?)\]/g;
  let match;
  while ((match = regex.exec(text)) !== null) {
    widgets.push({ 
      type: match[1], 
      args: match[2].split('|') 
    });
  }
  
  // 从原文中抹除完整的标签
  text = text.replace(regex, '').trim();
  
  // 流式过程中，防止半截标签出现导致画面闪烁 (例如 "[UI:Cl")
  if (props.message.streaming) {
    text = text.replace(/\[UI:[^\]]*$/, '').trim();
  }
  
  return { text, widgets };
});

// 流结束后才计算 markdown,流过程中返回 null 走原文渲染
const renderedHtml = computed(() => {
  if (props.message.streaming) return null;
  if (props.message.role === 'user') return null;            // 用户消息始终原文
  return renderMarkdown(parsedContent.value.text);
});

const initial = computed(() => (props.message.role === 'user' ? 'L' : 'A'));

function handleHtmlClick(e) {
  // 代码块"复制"按钮
  const copyBtn = e.target.closest('.code-copy-btn');
  if (copyBtn) {
    const b64Code = copyBtn.getAttribute('data-code');
    if (b64Code) {
      try {
        navigator.clipboard.writeText(decodeB64(b64Code));
        toast.success('代码已复制');
      } catch (err) {
        console.error('Failed to copy code', err);
        toast.error('复制失败');
      }
    }
    return;
  }

  // 如果点击的是 preview-html-btn 或其内部的 SVG/路径
  const btn = e.target.closest('.preview-html-btn');
  if (btn) {
    const b64Code = btn.getAttribute('data-code');
    if (b64Code) {
      try {
        const code = decodeB64(b64Code);
        emit('preview', { type: 'html', content: code });
      } catch (err) {
        console.error('Failed to decode HTML payload', err);
      }
    }
  }
}
</script>

<template>
  <article :class="['msg', message.role]">
    <div :class="['avatar', message.role]">{{ initial }}</div>

    <div class="bubble">
      <!-- 流式过程中:纯文本 + cursor,无 markdown 开销 -->
      <template v-if="message.streaming">
        <span class="plain-text">{{ parsedContent.text }}</span>
        <span class="cursor" aria-hidden="true"></span>
      </template>

      <!-- 流结束且是 AI 消息:一次性渲染 markdown -->
      <div
        v-else-if="message.role === 'ai' && renderedHtml"
        class="md"
        v-html="renderedHtml"
        @click="handleHtmlClick"
      ></div>

      <!-- 用户消息:纯文本(pre-wrap 保留换行) -->
      <template v-else>
        <div v-if="message.files && message.files.length > 0" class="msg-files">
          <div v-for="(f, i) in message.files" :key="i" class="msg-file-chip">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" style="margin-right: 4px; flex-shrink: 0;">
              <path d="M13 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z"></path>
              <polyline points="13 2 13 9 20 9"></polyline>
            </svg>
            <span class="file-name">{{ f }}</span>
          </div>
        </div>
        <div v-if="parsedContent.text">{{ parsedContent.text }}</div>
      </template>

      <!-- 动态挂载的 Generative UI 组件 -->
      <template v-for="(widget, idx) in parsedContent.widgets" :key="'widget-'+idx">
        <ClockWidget 
          v-if="widget.type === 'Clock'" 
          :time="widget.args[0]" 
          :location="widget.args[1]" 
        />
        <WeatherWidget 
          v-if="widget.type === 'Weather'" 
          :location="widget.args[0]" 
          :condition="widget.args[1]" 
          :temp="widget.args[2]" 
        />
        <WordWidget
          v-if="widget.type === 'Word'"
          :filename="widget.args[0]"
          :url="widget.args[1]"
          @preview="$emit('preview', $event)"
        />
      </template>
    </div>
  </article>
</template>

<style scoped>
.msg {
  display: flex;
  gap: 0.75rem;
  align-items: flex-end;
  max-width: 88%;
  animation: msgIn 0.5s var(--ease-out) both;
}
.msg.user { align-self: flex-end; flex-direction: row-reverse; }
.msg.ai   { align-self: flex-start; flex-direction: row; }

.avatar {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-family: var(--font-mono);
  font-size: 0.75rem;
  font-weight: 600;
  flex-shrink: 0;
  margin-bottom: 0.125rem;
  letter-spacing: 0;
}
.avatar.user {
  background: var(--accent);
  color: var(--accent-fg);
}
.avatar.ai {
  background: var(--bg-elevated);
  border: 1px solid var(--border-strong);
  color: var(--accent);
}

.bubble {
  font-size: var(--fs-md);
  line-height: 1.65;
  padding: 0.75rem 1rem;
  border-radius: var(--r-lg);
  word-wrap: break-word;
  overflow-wrap: break-word;
  min-width: 0;
}
.msg.user .bubble {
  background: var(--bg-user);
  border: 1px solid var(--border);
  border-top-right-radius: 0.3125rem;
  white-space: pre-wrap;
}
.msg.ai .bubble {
  background: transparent;
  border: 1px solid transparent;
  padding-left: 0;
  padding-right: 0;
  padding-top: 0.4375rem;
  white-space: normal;
}

/* 流式过程显示的纯文本,inline 让 cursor 跟在最后一个字符后面 */
.plain-text {
  white-space: pre-wrap;
  word-wrap: break-word;
}

.cursor {
  display: inline-block;
  width: 0.5ch;
  height: 1em;
  background: var(--accent);
  vertical-align: text-bottom;
  margin-left: 0.08em;
  animation: blink 1.1s steps(2) infinite;
}

@keyframes msgIn {
  from { opacity: 0; transform: translateY(6px); }
  to   { opacity: 1; transform: translateY(0); }
}
@keyframes blink {
  50% { opacity: 0; }
}

@media (max-width: 640px) {
  .msg { max-width: 95%; }
  .avatar { width: 26px; height: 26px; font-size: 0.6875rem; }
}

.msg-files {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-bottom: 6px;
}

.msg-file-chip {
  display: inline-flex;
  align-items: center;
  padding: 8px 12px;
  border-radius: 8px;
  background: var(--bg-elevated);
  border: 1px solid var(--border-strong);
  font-size: 13px;
  color: var(--fg);
  max-width: 250px;
}

.msg-file-chip .file-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

:deep(.code-block-wrapper) {
  position: relative;
  display: flex;
  flex-direction: column;
  background: #121214; /* Super sleek dark mode */
  border: 1px solid rgba(255, 255, 255, 0.08);
  border-radius: 0.75rem;
  overflow: hidden;
  margin: 0 0 1rem;
  box-shadow: 0 8px 30px rgba(0,0,0,0.4);
}

:deep(.code-block-header) {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0.75rem 1rem;
  background: rgba(255, 255, 255, 0.03);
  border-bottom: 1px solid rgba(255, 255, 255, 0.05);
}

:deep(.mac-dots) {
  display: flex;
  gap: 6px;
}

:deep(.mac-dots .dot) {
  width: 10px;
  height: 10px;
  border-radius: 50%;
}

:deep(.mac-dots .dot.red) { background: #ff5f56; border: 1px solid #e0443e; }
:deep(.mac-dots .dot.yellow) { background: #ffbd2e; border: 1px solid #dea123; }
:deep(.mac-dots .dot.green) { background: #27c93f; border: 1px solid #1aab29; }

:deep(.code-lang) {
  font-family: var(--font-mono);
  font-size: 0.75rem;
  color: var(--fg-muted);
  text-transform: uppercase;
  letter-spacing: 0.05em;
  font-weight: 600;
}

:deep(.code-header-right) {
  display: flex;
  align-items: center;
  gap: 0.625rem;
}

:deep(.code-copy-btn) {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 4px;
  border-radius: 5px;
  background: transparent;
  border: none;
  color: var(--fg-muted);
  cursor: pointer;
  opacity: 0;
  transition: opacity var(--t-fast), color var(--t-fast), background var(--t-fast);
}

:deep(.code-block-wrapper:hover) .code-copy-btn {
  opacity: 1;
}

:deep(.code-copy-btn:hover) {
  color: var(--fg);
  background: rgba(255, 255, 255, 0.08);
}

:deep(.code-block-wrapper > pre) {
  margin: 0 !important;
  border: none !important;
  border-radius: 0 !important;
  background: transparent !important;
}

:deep(.preview-action-bar) {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 0.5rem 0.75rem;
  background: rgba(255, 255, 255, 0.02);
  border-top: 1px solid rgba(255, 255, 255, 0.05);
}

:deep(.preview-html-btn) {
  display: inline-flex;
  align-items: center;
  gap: 0.4rem;
  background: rgba(220, 245, 117, 0.05);
  color: var(--accent);
  border: 1px solid rgba(220, 245, 117, 0.15);
  padding: 0.35rem 0.8rem;
  border-radius: 9999px; /* Pill shape */
  font-size: 0.75rem;
  font-weight: 600;
  letter-spacing: 0.03em;
  cursor: pointer;
  transition: all 0.25s ease;
  margin-left: auto;
}

:deep(.preview-html-btn:hover) {
  background: rgba(220, 245, 117, 0.15);
  border-color: rgba(220, 245, 117, 0.5);
  transform: translateY(-2px);
}
</style>