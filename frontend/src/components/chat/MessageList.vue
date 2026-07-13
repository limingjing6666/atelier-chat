<script setup>
/**
 * MessageList. Scrollable transcript.
 * Auto-scrolls to bottom whenever messages change or a token streams in.
 * Watches DOM directly via watchEffect on `messages` (no scroll listeners).
 */
import { ref, watch, nextTick } from 'vue';
import MessageItem from './MessageItem.vue';
import EmptyState from './EmptyState.vue';

const props = defineProps({
  messages: { type: Array, required: true }
});
defineEmits(['pick-prompt']);

const scroller = ref(null);

// Re-scroll after Vue has flushed the DOM update.
watch(
  () => props.messages.map(m => m.content).join(''),
  async () => {
    await nextTick();
    if (scroller.value) {
      scroller.value.scrollTo({
        top: scroller.value.scrollHeight,
        behavior: 'smooth'
      });
    }
  }
);
</script>

<template>
  <main ref="scroller" class="chat thin-scroll">
    <div class="chat-inner">
      <EmptyState v-if="messages.length === 0" @pick="$emit('pick-prompt', $event)" />

      <MessageItem
        v-for="m in messages"
        :key="m.id"
        :message="m"
      />
    </div>
  </main>
</template>

<style scoped>
.chat {
  flex: 1;
  overflow-y: auto;
  scroll-behavior: smooth;
  padding: 2rem 1.75rem 1rem;
}
.chat-inner {
  max-width: 760px;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 1.75rem;
}

@media (max-width: 640px) {
  .chat { padding: 1.5rem 1.125rem 0.75rem; }
}
</style>