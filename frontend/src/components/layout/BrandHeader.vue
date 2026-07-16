<script setup>
/**
 * BrandHeader. Top app bar for the main chat area.
 */
defineProps({
  sessionShort: { type: String, required: true },
  isStreaming: { type: Boolean, default: false },
  idle: { type: Boolean, default: false },
  soulName: { type: String, default: null },
  isSidebarCollapsed: { type: Boolean, default: false }
});
defineEmits(['reset-session', 'toggle-sidebar']);
</script>

<template>
  <header class="brand-row">
    <div class="brand">
      <button class="toggle-sidebar-btn" @click="$emit('toggle-sidebar')" title="切换侧边栏">
        <svg v-if="!isSidebarCollapsed" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <rect x="3" y="3" width="18" height="18" rx="2" ry="2"></rect>
          <line x1="9" y1="3" x2="9" y2="21"></line>
        </svg>
        <svg v-else width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <rect x="3" y="3" width="18" height="18" rx="2" ry="2"></rect>
          <line x1="9" y1="3" x2="9" y2="21"></line>
          <!-- small arrow indicating expand -->
          <polyline points="13 8 17 12 13 16"></polyline>
        </svg>
      </button>

      <div class="brand-icon">
        <svg viewBox="0 0 24 24" width="20" height="20" fill="none" xmlns="http://www.w3.org/2000/svg">
          <path d="M12 2L14.8 9.2L22 12L14.8 14.8L12 22L9.2 14.8L2 12L9.2 9.2L12 2Z" fill="var(--accent)" />
        </svg>
      </div>
      <div class="brand-text">
        <span class="brand-name">Atelier 助手</span>
        <span class="brand-subtitle">
          <template v-if="soulName">🤖 {{ soulName }}</template>
          <template v-else>智能 · 高效 · 专业</template>
        </span>
      </div>
    </div>
  </header>
</template>

<style scoped>
.brand-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 1.125rem 1.75rem;
  flex-shrink: 0;
  border-bottom: 1px solid rgba(255, 255, 255, 0.05); /* Subtle border */
}

.brand {
  display: flex;
  align-items: center;
  gap: 0.75rem;
}

.toggle-sidebar-btn {
  background: transparent;
  border: none;
  color: var(--fg-muted);
  cursor: pointer;
  padding: 6px;
  border-radius: 6px;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.2s ease;
  margin-right: 4px;
}

.toggle-sidebar-btn:hover {
  background: rgba(255, 255, 255, 0.1);
  color: var(--fg);
}

.brand-icon {
  display: flex;
  align-items: center;
  justify-content: center;
}

.brand-text {
  display: flex;
  flex-direction: column;
}

.brand-name {
  font-weight: 600;
  font-size: var(--fs-md);
  color: #fff;
  line-height: 1.2;
}

.brand-subtitle {
  font-size: 11px;
  color: var(--fg-subtle);
  margin-top: 2px;
}

</style>