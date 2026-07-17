<script setup>
import { computed } from 'vue';

const props = defineProps({
  text: { type: String, required: true },
  disabled: { type: Boolean, default: false },
  speed: { type: Number, default: 3 },
  className: { type: String, default: '' },
});

const animationDuration = computed(() => `${props.speed}s`);
</script>

<template>
  <div
    class="shiny-text"
    :class="[{ disabled: disabled }, className]"
    :style="{ animationDuration }"
  >
    {{ text }}
  </div>
</template>

<style scoped>
.shiny-text {
  color: #b5b5b5a4;
  background: linear-gradient(
    120deg,
    rgba(255, 255, 255, 0) 40%,
    rgba(255, 255, 255, 0.8) 50%,
    rgba(255, 255, 255, 0) 60%
  );
  background-size: 200% 100%;
  -webkit-background-clip: text;
  background-clip: text;
  display: inline-block;
  animation: shine linear infinite;
}

.shiny-text.disabled {
  animation: none;
}

@keyframes shine {
  0% { background-position: 100% 50%; }
  100% { background-position: -100% 50%; }
}
</style>
