<script setup>
/**
 * EmptyState. Shown when no messages yet.
 * Composes a quiet headline with clickable prompt starters so first-time
 * users have an on-ramp instead of a blank box.
 */
import { PhArrowRight } from '@phosphor-icons/vue';
import SoulSelector from './SoulSelector.vue';
import BlurText from '@/components/ui/BlurText.vue';

const emit = defineEmits(['pick']);

const prompts = [
  {
    title: '帮我排查一段代码 Bug',
    text: '我有一段代码运行报错，帮我看看哪里出了问题。'
  },
  {
    title: '头脑风暴几个酷炫的名字',
    text: '我们打算开发一款极客风格的聊天工具，请给出几个比较酷炫的名字。'
  },
  {
    title: '写一封周报邮件',
    text: '帮我草拟一封邮件，跟领导汇报这周前端 UI 的重构进度。'
  },
  {
    title: '用通俗的语言解释概念',
    text: '用大白话解释一下前端路由的工作原理，最好带一点简单的比喻。'
  }
];

function pick(p) {
  emit('pick', p.text);
}
</script>

<template>
  <section class="empty">
    <h1>
      <BlurText text="今天想聊点什么？" :delay="40" animateBy="words" />
    </h1>
    <p class="subtitle">
      随时提问，按需切换对话角色，或者直接从下方选择一个话题开始。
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
        <span class="starter-label">{{ p.title }}</span>
        <PhArrowRight :size="14" class="arrow-icon" />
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
  align-items: center;
  gap: 1rem;
  padding: 2rem 0;
  text-align: center;
}

h1 {
  font-size: 1.75rem;
  font-weight: 600;
  letter-spacing: -0.02em;
  color: #ffffff;
  margin: 0;
}

.subtitle {
  color: rgba(255, 255, 255, 0.5);
  font-size: 0.95rem;
  line-height: 1.5;
  max-width: 420px;
  margin: 0.25rem 0 1rem;
}

.starters {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 0.75rem;
  margin-top: 1rem;
  max-width: 600px;
}

.starter {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.6rem 1.2rem;
  background: rgba(255, 255, 255, 0.03);
  border: 1px solid rgba(255, 255, 255, 0.08);
  border-radius: 999px;
  color: rgba(255, 255, 255, 0.75);
  cursor: pointer;
  transition: all 0.25s cubic-bezier(0.16, 1, 0.3, 1);
  font-size: 0.85rem;
}

.starter:hover {
  background: rgba(255, 255, 255, 0.08);
  color: #fff;
  border-color: rgba(220, 245, 117, 0.3);
  transform: translateY(-2px);
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.2);
}

.arrow-icon {
  opacity: 0.5;
  transition: transform 0.2s, opacity 0.2s;
}

.starter:hover .arrow-icon {
  opacity: 1;
  transform: translateX(2px);
  color: var(--accent);
}

@media (max-width: 640px) {
  h1 { font-size: 1.875rem; }
}
</style>