<script setup>
import { ref, onMounted, computed } from 'vue';

const props = defineProps({
  text: { type: String, required: true },
  delay: { type: Number, default: 50 },
  animateBy: { type: String, default: 'words' }, // 'words' or 'letters'
  direction: { type: String, default: 'top' }, // 'top' or 'bottom'
  className: { type: String, default: '' }
});

const elements = computed(() => {
  if (props.animateBy === 'words') {
    return props.text.split(' ');
  }
  return props.text.split('');
});

const isVisible = ref(false);

onMounted(() => {
  setTimeout(() => {
    isVisible.value = true;
  }, 100);
});

const getTransform = () => {
  if (props.direction === 'top') return 'translate3d(0, -10px, 0)';
  return 'translate3d(0, 10px, 0)';
};
</script>

<template>
  <div class="blur-text" :class="className">
    <span
      v-for="(el, index) in elements"
      :key="index"
      class="blur-element"
      :class="{ visible: isVisible }"
      :style="{
        transitionDelay: `${index * delay}ms`,
        transform: isVisible ? 'translate3d(0,0,0)' : getTransform()
      }"
    >
      {{ el }}{{ animateBy === 'words' && index < elements.length - 1 ? ' ' : '' }}
    </span>
  </div>
</template>

<style scoped>
.blur-text {
  margin: 0;
  display: inline-flex;
  flex-wrap: wrap;
  gap: 0.25em;
}

.blur-element {
  display: inline-block;
  opacity: 0;
  filter: blur(10px);
  transition: opacity 0.8s ease, filter 0.8s ease, transform 0.8s cubic-bezier(0.25, 1, 0.5, 1);
  will-change: transform, opacity, filter;
}

.blur-element.visible {
  opacity: 1;
  filter: blur(0px);
}
</style>
