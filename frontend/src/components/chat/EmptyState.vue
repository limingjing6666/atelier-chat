<script setup>
/**
 * EmptyState. Shown when no messages yet.
 * Composes a quiet headline with clickable prompt starters so first-time
 * users have an on-ramp instead of a blank box.
 */
import { PhSparkle, PhCode, PhLightbulb, PhPenNib } from '@phosphor-icons/vue';
import SoulSelector from './SoulSelector.vue';

const emit = defineEmits(['pick']);

const prompts = [
  {
    icon: PhSparkle,
    label: 'Explain',
    title: 'A complex topic',
    text: 'Explain how neural networks learn. Use a concrete analogy and keep it under 200 words.'
  },
  {
    icon: PhCode,
    label: 'Debug',
    title: 'Tricky code',
    text: 'Help me debug a function that returns the wrong value when given valid input.'
  },
  {
    icon: PhLightbulb,
    label: 'Brainstorm',
    title: 'Creative names',
    text: 'Give me 5 distinct names for a developer productivity tool. Mix serious and playful.'
  },
  {
    icon: PhPenNib,
    label: 'Draft',
    title: 'A short email',
    text: 'Draft a friendly but concise email to reschedule a meeting to next Wednesday afternoon.'
  }
];

function pick(p) {
  emit('pick', p.text);
}
</script>

<template>
  <section class="empty">
    <div class="tag">Atelier</div>
    <h1>Begin <em>a thought</em>.</h1>
    <p>Ask anything. Responses arrive as the model produces them, token by token.</p>
    
    <SoulSelector />

    <div class="starters">
      <button
        v-for="(p, i) in prompts"
        :key="i"
        class="starter"
        type="button"
        @click="pick(p)"
      >
        <span class="starter-icon">
          <component :is="p.icon" :size="18" weight="regular" />
        </span>
        <span class="starter-body">
          <span class="starter-label">{{ p.label }}</span>
          <span class="starter-title">{{ p.title }}</span>
        </span>
      </button>
    </div>
  </section>
</template>

<style scoped>
.empty {
  min-height: 58dvh;
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 1rem;
  padding: 2rem 0;
}

.tag {
  font-family: var(--font-mono);
  font-size: var(--fs-sm);
  letter-spacing: 0.18em;
  text-transform: uppercase;
  color: var(--fg-subtle);
}

h1 {
  font-size: var(--fs-xl);
  font-weight: 400;
  letter-spacing: -0.028em;
  line-height: 1.1;
  color: var(--fg);
  max-width: 16ch;
  padding-bottom: 0.25rem;
}
h1 em {
  color: var(--accent);
  font-style: italic;
  font-weight: 400;
}

p {
  color: var(--fg-muted);
  font-size: var(--fs-md);
  line-height: 1.55;
  max-width: 42ch;
  margin-top: 0.25rem;
}

.starters {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0.625rem;
  margin-top: 1.5rem;
  max-width: 620px;
}

.starter {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  padding: 0.875rem 1rem;
  background: transparent;
  border: 1px solid var(--border);
  border-radius: 0.625rem;
  text-align: left;
  cursor: pointer;
  transition: border-color var(--t-base), background var(--t-base), transform var(--t-fast);
}
.starter:hover {
  border-color: var(--border-strong);
  background: var(--bg-elevated);
}
.starter:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 2px;
}
.starter:active { transform: translateY(1px); }

.starter-icon {
  display: inline-flex;
  width: 34px;
  height: 34px;
  border-radius: 0.5rem;
  align-items: center;
  justify-content: center;
  background: var(--bg-elevated);
  color: var(--accent);
  flex-shrink: 0;
}

.starter-body {
  display: flex;
  flex-direction: column;
  gap: 0.1875rem;
  min-width: 0;
}

.starter-label {
  font-family: var(--font-mono);
  font-size: var(--fs-xs);
  letter-spacing: 0.14em;
  text-transform: uppercase;
  color: var(--fg-subtle);
}

.starter-title {
  font-size: var(--fs-md);
  font-weight: 500;
  color: var(--fg);
  letter-spacing: -0.005em;
}

@media (max-width: 640px) {
  .starters { grid-template-columns: 1fr; }
  h1 { font-size: 1.875rem; }
}
</style>