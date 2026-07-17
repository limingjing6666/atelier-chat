<script setup>
const props = defineProps({
  as: { type: String, default: 'div' },
  className: { type: String, default: '' },
  color: { type: String, default: 'rgba(220, 245, 117, 0.8)' },
  speed: { type: String, default: '4s' },
});
</script>

<template>
  <component :is="as" class="star-border-container" :class="className">
    <div
      class="border-gradient-bottom"
      :style="{ background: `radial-gradient(circle, ${color}, transparent 20%)`, animationDuration: speed }"
    ></div>
    <div
      class="border-gradient-top"
      :style="{ background: `radial-gradient(circle, ${color}, transparent 20%)`, animationDuration: speed }"
    ></div>
    <div class="inner-content">
      <slot></slot>
    </div>
  </component>
</template>

<style scoped>
.star-border-container {
  position: relative;
  display: inline-block;
  padding: 1px;
  overflow: hidden;
  border-radius: inherit;
  background: transparent;
  width: 100%;
}

.border-gradient-bottom,
.border-gradient-top {
  position: absolute;
  width: 300%;
  height: 50%;
  opacity: 0.7;
  z-index: 0;
  pointer-events: none;
}

.border-gradient-bottom {
  bottom: -50%;
  left: -100%;
  animation: star-movement-bottom linear infinite alternate;
}

.border-gradient-top {
  top: -50%;
  left: -100%;
  animation: star-movement-top linear infinite alternate;
}

.inner-content {
  position: relative;
  z-index: 1;
  background: var(--bg);
  border-radius: inherit;
  width: 100%;
  height: 100%;
}

@keyframes star-movement-bottom {
  0% { transform: translate(0%, 0%); }
  100% { transform: translate(100%, 0%); }
}

@keyframes star-movement-top {
  0% { transform: translate(100%, 0%); }
  100% { transform: translate(0%, 0%); }
}
</style>
