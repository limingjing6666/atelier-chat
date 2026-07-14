<script setup>
/**
 * BrandHeader. Top app bar for the main chat area.
 */
defineProps({
  sessionShort: { type: String, required: true },
  isStreaming: { type: Boolean, default: false },
  idle: { type: Boolean, default: false },
  soulName: { type: String, default: null }
});
defineEmits(['reset-session']);
</script>

<template>
  <header class="brand-row">
    <div class="brand">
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