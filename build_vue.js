const fs = require('fs');
const content = fs.readFileSync('ballpit.jsx', 'utf-8');
const reactPartIndex = content.indexOf('const Ballpit = ');
const jsCode = content.substring(0, reactPartIndex);

const vueCode = `<template>
  <div class="ballpit-wrapper">
    <canvas ref="canvasRef" style="width: 100%; height: 100%; display: block;"></canvas>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue';
${jsCode}

const props = defineProps({
  count: { type: Number, default: 200 },
  colors: { type: Array, default: () => [0xffffff, 0xd9f95d, 0x222222, 0xaaff00] },
  ambientColor: { type: Number, default: 0xffffff },
  ambientIntensity: { type: Number, default: 1 },
  lightIntensity: { type: Number, default: 200 },
  materialParams: {
    type: Object,
    default: () => ({
      metalness: 0.5,
      roughness: 0.5,
      clearcoat: 1,
      clearcoatRoughness: 0.15
    })
  },
  minSize: { type: Number, default: 0.5 },
  maxSize: { type: Number, default: 1 },
  size0: { type: Number, default: 1 },
  gravity: { type: Number, default: 0.5 },
  friction: { type: Number, default: 0.9975 },
  wallBounce: { type: Number, default: 0.95 },
  maxVelocity: { type: Number, default: 0.15 },
  maxX: { type: Number, default: 5 },
  maxY: { type: Number, default: 5 },
  maxZ: { type: Number, default: 2 },
  controlSphere0: { type: Boolean, default: false },
  followCursor: { type: Boolean, default: true }
});

const canvasRef = ref(null);
let spheresInstance = null;

onMounted(() => {
  if (canvasRef.value) {
    spheresInstance = createBallpit(canvasRef.value, props);
  }
});

onBeforeUnmount(() => {
  if (spheresInstance) {
    spheresInstance.dispose();
  }
});
</script>

<style scoped>
.ballpit-wrapper {
  position: fixed;
  top: 0;
  left: 0;
  width: 100vw;
  height: 100vh;
  z-index: 0;
  pointer-events: auto;
  background: transparent;
}
</style>`;

fs.writeFileSync('frontend/src/components/backgrounds/BallpitBackground.vue', vueCode);
console.log('Done!');
