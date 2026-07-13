<script setup>
/**
 * MessageItem. A single chat message with avatar.
 *
 * - User messages: right-aligned, lime avatar with initial, subtle bubble bg.
 * - AI messages: left-aligned, outlined avatar, transparent bubble,
 *   rendered through markdown for full formatting.
 * - Streaming cursor sits at the end of the bubble content.
 */
import { computed } from 'vue';
import { renderMarkdown } from '@/utils/markdown';

const props = defineProps({
  message: { type: Object, required: true }
});

const renderedContent = computed(() => {
  if (props.message.role === 'user') return null;
  return renderMarkdown(props.message.content);
});

const initial = computed(() => (props.message.role === 'user' ? 'L' : 'A'));
</script>

<template>
  <article :class="['msg', message.role]">
    <div :class="['avatar', message.role]">{{ initial }}</div>

    <div class="bubble">
      <div v-if="renderedContent !== null" class="md" v-html="renderedContent"></div>
      <template v-else>{{ message.content }}</template>

      <span v-if="message.streaming" class="cursor" aria-hidden="true"></span>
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