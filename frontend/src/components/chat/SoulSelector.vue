<script setup>
import { ref, onMounted } from 'vue';
import { listSouls } from '@/api/souls';
import { storeToRefs } from 'pinia';
import { useChatStore } from '@/stores/chat';
import { PhRobot, PhUserCircle } from '@phosphor-icons/vue';

const chatStore = useChatStore();
const { pendingSoulId } = storeToRefs(chatStore);

const souls = ref([]);
const isLoading = ref(false);

async function loadSouls() {
  isLoading.value = true;
  try {
    souls.value = await listSouls();
  } catch (err) {
    console.error('Failed to load souls:', err);
  } finally {
    isLoading.value = false;
  }
}

onMounted(() => {
  loadSouls();
});

function selectSoul(id) {
  pendingSoulId.value = id;
}
</script>

<template>
  <div class="soul-selector">
    <div class="selector-title">Select Personality</div>
    <div v-if="isLoading" class="loading-state">Loading...</div>
    <div v-else class="soul-pills">
      <button 
        class="soul-pill" 
        :class="{ active: pendingSoulId === null }"
        @click="selectSoul(null)"
      >
        <PhRobot :size="16" />
        Default Assistant
      </button>
      <button 
        v-for="s in souls" 
        :key="s.id"
        class="soul-pill"
        :class="{ active: pendingSoulId === s.id }"
        @click="selectSoul(s.id)"
      >
        <PhUserCircle :size="16" />
        {{ s.name }}
      </button>
    </div>
  </div>
</template>

<style scoped>
.soul-selector {
  margin-top: 0.5rem;
  margin-bottom: 1rem;
}

.selector-title {
  font-family: var(--font-mono);
  font-size: var(--fs-xs);
  letter-spacing: 0.05em;
  color: var(--fg-subtle);
  margin-bottom: 0.75rem;
}

.soul-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
}

.soul-pill {
  display: inline-flex;
  align-items: center;
  gap: 0.375rem;
  padding: 0.375rem 0.75rem;
  background: var(--bg-elevated);
  border: 1px solid var(--border);
  border-radius: 9999px;
  color: var(--fg-muted);
  font-size: var(--fs-sm);
  cursor: pointer;
  transition: all var(--t-fast);
}

.soul-pill:hover {
  border-color: var(--border-strong);
  color: var(--fg);
}

.soul-pill.active {
  background: rgba(var(--accent-rgb), 0.1);
  border-color: var(--accent);
  color: var(--accent);
}
</style>
