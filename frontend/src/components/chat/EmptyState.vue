<script setup>
/**
 * EmptyState. Shown when no messages yet.
 * Composes a quiet headline with clickable prompt starters so first-time
 * users have an on-ramp instead of a blank box.
 */
import { PhSparkle, PhCode, PhLightbulb, PhPenNib } from '@phosphor-icons/vue';
import SoulSelector from './SoulSelector.vue';
import ShinyText from '@/components/ui/ShinyText.vue';
import BlurText from '@/components/ui/BlurText.vue';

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
    <div class="tag">
      <ShinyText text="Atelier" :speed="3" />
    </div>
    <h1>
      <BlurText text="Begin" :delay="60" animateBy="words" />
      <em><BlurText text="a thought." :delay="80" animateBy="words" /></em>
    </h1>
    <p>
      <BlurText text="Ask anything. Responses arrive as the model produces them, token by token." :delay="20" animateBy="words" />
    </p>
    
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
  font-weight: 700;
  letter-spacing: -0.04em;
  line-height: 1.1;
  color: #ffffff;
  max-width: 16ch;
  padding-bottom: 0.25rem;
  text-shadow: 0 4px 12px rgba(0, 0, 0, 0.3);
}
h1 em {
  color: var(--accent);
  font-style: italic;
  font-weight: 600;
  text-shadow: 0 0 24px rgba(220, 245, 117, 0.5), 0 0 40px rgba(220, 245, 117, 0.2);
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
  padding: 1rem;
  background: rgba(20, 20, 25, 0.5);
  backdrop-filter: blur(12px);
  border: 1px solid rgba(255, 255, 255, 0.05);
  border-radius: 12px;
  text-align: left;
  cursor: pointer;
  transition: all 0.3s cubic-bezier(0.175, 0.885, 0.32, 1.275);
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.2);
}
.starter:hover {
  border-color: rgba(220, 245, 117, 0.3);
  background: rgba(30, 30, 35, 0.6);
  transform: translateY(-2px) scale(1.02);
  box-shadow: 0 12px 32px rgba(0, 0, 0, 0.3), 0 0 20px rgba(220, 245, 117, 0.08);
}
.starter:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 2px;
}
.starter:active { transform: translateY(1px) scale(0.98); }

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
  font-size: 10px;
  letter-spacing: 0.18em;
  text-transform: uppercase;
  color: var(--accent);
  opacity: 0.9;
  font-weight: 600;
}

.starter-title {
  font-size: var(--fs-md);
  font-weight: 600;
  color: #ffffff;
  letter-spacing: -0.01em;
}

@media (max-width: 640px) {
  .starters { grid-template-columns: 1fr; }
  h1 { font-size: 1.875rem; }
}
</style>