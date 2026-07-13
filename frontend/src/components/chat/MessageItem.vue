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

const props = defineProps({
  message: { type: Object, required: true }
});

// 流结束后才计算 markdown,流过程中返回 null 走原文渲染
const renderedHtml = computed(() => {
  if (props.message.streaming) return null;
  if (props.message.role === 'user') return null;            // 用户消息始终原文
  return renderMarkdown(props.message.content);
});

const initial = computed(() => (props.message.role === 'user' ? 'L' : 'A'));
</script>

<template>
  <article :class="['msg', message.role]">
    <div :class="['avatar', message.role]">{{ initial }}</div>

    <div class="bubble">
      <!-- 流式过程中:纯文本 + cursor,无 markdown 开销 -->
      <template v-if="message.streaming">
        <span class="plain-text">{{ message.content }}</span>
        <span class="cursor" aria-hidden="true"></span>
      </template>

      <!-- 流结束且是 AI 消息:一次性渲染 markdown -->
      <div
        v-else-if="message.role === 'ai' && renderedHtml"
        class="md"
        v-html="renderedHtml"
      ></div>

      <!-- 用户消息:纯文本(pre-wrap 保留换行) -->
      <template v-else>
        {{ message.content }}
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
</style>