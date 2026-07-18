<script setup>
import { computed, ref, watch } from 'vue';

const props = defineProps({
  code: {
    type: String,
    required: true
  }
});

const loading = ref(true);

const fullSrcDoc = computed(() => {
  const tailwindScript = '<script src="https://cdn.tailwindcss.com"></s' + 'cript>';
  let html = props.code;

  if (html.includes('<head>')) {
    html = html.replace('<head>', '<head>' + tailwindScript);
  } else if (html.includes('<html>')) {
    html = html.replace('<html>', '<html><head>' + tailwindScript + '</head>');
  } else {
    html = `<!DOCTYPE html><html><head>${tailwindScript}</head><body style="margin:0; padding:16px; min-height: 100vh;">${html}</body></html>`;
  }
  
  return html;
});

// 内容变化时重新进入加载态,iframe onload 后再淡入
watch(fullSrcDoc, () => {
  loading.value = true;
});

function onIframeLoad() {
  loading.value = false;
}
</script>

<template>
  <div class="html-preview-container">
    <!-- iframe 加载完成前的 loading,消除白屏闪烁 -->
    <div v-if="loading" class="loading-state">
      <svg class="spinner" viewBox="0 0 50 50">
        <circle class="path" cx="25" cy="25" r="20" fill="none" stroke-width="5"></circle>
      </svg>
      <span>正在渲染页面...</span>
    </div>

    <iframe
      :srcdoc="fullSrcDoc"
      sandbox="allow-scripts allow-forms allow-popups"
      class="html-iframe"
      :class="{ 'is-ready': !loading }"
      @load="onIframeLoad"
    ></iframe>
  </div>
</template>

<style scoped>
.html-preview-container {
  position: relative;
  width: 100%;
  height: 100%;
  background-color: #ffffff; /* 预览区域默认给白底，方便大多数 HTML 的正常显示 */
  display: flex;
  flex-direction: column;
}

.html-iframe {
  flex: 1;
  width: 100%;
  border: none;
  background-color: #ffffff;
  opacity: 0;
  transition: opacity 0.3s ease;
}

.html-iframe.is-ready {
  opacity: 1;
}

.loading-state {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 16px;
  color: #666666;
  font-size: 14px;
  background: #f4f6f8;
  z-index: 1;
}

.spinner {
  animation: rotate 2s linear infinite;
  width: 48px;
  height: 48px;
}

.spinner .path {
  stroke: #65a30d; /* accent 的深色变体,浅底上保证对比度 */
  stroke-linecap: round;
  animation: dash 1.5s ease-in-out infinite;
}

@keyframes rotate {
  100% { transform: rotate(360deg); }
}

@keyframes dash {
  0% { stroke-dasharray: 1, 150; stroke-dashoffset: 0; }
  50% { stroke-dasharray: 90, 150; stroke-dashoffset: -35; }
  100% { stroke-dasharray: 90, 150; stroke-dashoffset: -124; }
}
</style>
