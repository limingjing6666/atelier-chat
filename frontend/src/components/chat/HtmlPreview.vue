<script setup>
import { computed } from 'vue';

const props = defineProps({
  code: {
    type: String,
    required: true
  }
});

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
</script>

<template>
  <div class="html-preview-container">
    <iframe
      :srcdoc="fullSrcDoc"
      sandbox="allow-scripts allow-forms allow-popups"
      class="html-iframe"
    ></iframe>
  </div>
</template>

<style scoped>
.html-preview-container {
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
}
</style>
