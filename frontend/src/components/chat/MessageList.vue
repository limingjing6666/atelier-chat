<script setup>
/**
 * MessageList. Scrollable transcript.
 *
 * Auto-scrolls to bottom when messages change.
 *
 * 关键:用 rAF throttle,流式过程每秒几十个 token 不再触发几十次 smooth scroll
 * (平滑滚动有动画,被快速打断时会卡顿抖动)。
 *
 * 顺带:
 *   - 只在"用户已经在底部"时自动滚动,避免用户向上翻看历史时被强行拽到底部
 */
import { ref, watch, nextTick, onUnmounted } from 'vue';
import MessageItem from './MessageItem.vue';
import EmptyState from './EmptyState.vue';

const props = defineProps({
  messages: { type: Array, required: true }
});
defineEmits(['pick-prompt', 'preview']);

const scroller = ref(null);

// rAF 节流:同一帧内多次调用只触发最后一次
let pendingRaf = null;
function scheduleScroll() {
  if (pendingRaf !== null) return;
  pendingRaf = requestAnimationFrame(() => {
    pendingRaf = null;
    if (!scroller.value) return;
    // 用户已经在底部(或非常接近)才自动滚,否则尊重用户的滚动位置
    const distanceToBottom =
      scroller.value.scrollHeight -
      scroller.value.scrollTop -
      scroller.value.clientHeight;
    if (distanceToBottom < 80) {
      scroller.value.scrollTop = scroller.value.scrollHeight;
    }
  });
}

// 监听最后一条消息的内容变化(流式输出只发生在末尾),
// 避免对全量消息做 join 带来的 O(总量) 开销
watch(
  () => props.messages[props.messages.length - 1]?.content,
  () => {
    scheduleScroll();
  }
);

// 监听消息数组的变化(发送新消息、或者切换会话加载历史记录)
watch(
  () => props.messages.length,
  () => {
    // 数组长度发生变化，说明是新消息或者新会话，直接强制滚动到底部
    nextTick(() => {
      if (scroller.value) {
        scroller.value.scrollTop = scroller.value.scrollHeight;
      }
    });
  }
);

onUnmounted(() => {
  if (pendingRaf !== null) {
    cancelAnimationFrame(pendingRaf);
    pendingRaf = null;
  }
});
</script>

<template>
  <div ref="scroller" class="chat thin-scroll">
    <div class="chat-inner">
      <EmptyState v-if="messages.length === 0" @pick="$emit('pick-prompt', $event)" />

      <MessageItem
        v-for="m in messages"
        :key="m.id"
        :message="m"
        @preview="$emit('preview', $event)"
      />
    </div>
  </div>
</template>

<style scoped>
.chat {
  flex: 1;
  overflow-y: auto;
  /* 不再设 scroll-behavior: smooth;改用 JS 立即滚动,
     配合 rAF throttle,避免 smooth 动画互相打断 */
  padding: 2rem 1.75rem 1rem;
}
.chat-inner {
  max-width: 960px;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 1.75rem;
}

@media (max-width: 640px) {
  .chat { padding: 1.5rem 1.125rem 0.75rem; }
}
</style>