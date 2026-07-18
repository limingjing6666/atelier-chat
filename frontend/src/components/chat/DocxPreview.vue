<script setup>
import { ref, watch } from 'vue';
import * as docx from 'docx-preview';

const props = defineProps({
  url: { type: String, required: true }
});

const container = ref(null);
const loading = ref(true);
const error = ref(null);

const renderDocx = async (fileUrl) => {
  if (!fileUrl) return;
  loading.value = true;
  error.value = null;
  
  try {
    // 相对路径(/files/...)直接走同源,dev 由 vite proxy 转发到后端
    const response = await fetch(fileUrl);
    if (!response.ok) {
      throw new Error(`无法获取文件: ${response.statusText}`);
    }
    const blob = await response.blob();
    
    // 清空旧内容
    if (container.value) {
      container.value.innerHTML = '';
      await docx.renderAsync(blob, container.value, null, {
        className: 'docx-viewer',
        inWrapper: true,
        ignoreWidth: false,
        ignoreHeight: false,
        ignoreFonts: false,
        breakPages: true,
        ignoreLastRenderedPageBreak: true,
        experimental: false,
        trimXmlDeclaration: true,
        debug: false,
      });
    }
  } catch (err) {
    console.error('Word 预览失败', err);
    error.value = err.message;
  } finally {
    loading.value = false;
  }
};

// immediate: true 同时覆盖首次挂载与后续 url 变化
watch(() => props.url, renderDocx, { immediate: true });
</script>

<template>
  <div class="docx-preview-container">
    <div v-if="loading" class="loading-state">
      <svg class="spinner" viewBox="0 0 50 50">
        <circle class="path" cx="25" cy="25" r="20" fill="none" stroke-width="5"></circle>
      </svg>
      <span>正在渲染文档...</span>
    </div>
    
    <div v-else-if="error" class="error-state">
      <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="error-icon">
        <circle cx="12" cy="12" r="10"></circle>
        <line x1="12" y1="8" x2="12" y2="12"></line>
        <line x1="12" y1="16" x2="12.01" y2="16"></line>
      </svg>
      <span>{{ error }}</span>
    </div>
    
    <div ref="container" class="docx-container" v-show="!loading && !error"></div>
  </div>
</template>

<style scoped>
.docx-preview-container {
  width: 100%;
  height: 100%;
  background-color: #f4f6f8; /* 质感浅灰背景，像真实的编辑画布 */
  display: flex;
  flex-direction: column;
  overflow: hidden; /* 隐藏外层滚动条，交给内部 */
}

.docx-container {
  flex: 1;
  width: 100%;
  height: 100%;
  overflow-y: auto;
  overflow-x: hidden;
  /* 优雅的平滑滚动 */
  scroll-behavior: smooth;
  /* 渲染完成后淡入,避免内容突兀出现 */
  animation: docxFadeIn 0.35s ease both;
}

@keyframes docxFadeIn {
  from { opacity: 0; transform: translateY(6px); }
  to   { opacity: 1; transform: translateY(0); }
}

/* 自定义滚动条，使其更细致 */
.docx-container::-webkit-scrollbar {
  width: 10px;
}
.docx-container::-webkit-scrollbar-track {
  background: transparent;
}
.docx-container::-webkit-scrollbar-thumb {
  background-color: rgba(0, 0, 0, 0.15);
  border-radius: 8px;
  border: 2px solid #f4f6f8; /* 与背景色相同，制造悬浮感 */
}
.docx-container::-webkit-scrollbar-thumb:hover {
  background-color: rgba(0, 0, 0, 0.25);
}

/* 覆盖默认的渲染样式以实现高级感纸张效果 */
:deep(.docx-wrapper) {
  background: transparent !important;
  padding: 40px 20px !important;
  display: flex;
  flex-direction: column;
  align-items: center;
}

:deep(.docx-wrapper > section.docx) {
  background: #ffffff !important;
  box-shadow: 0 10px 40px rgba(0, 0, 0, 0.08), 0 0 2px rgba(0,0,0,0.05) !important;
  border-radius: 6px !important;
  margin: 0 auto 30px auto !important;
  transition: box-shadow 0.3s ease;
  min-height: 800px !important; /* 确保是纸张形状 */
}

:deep(.docx-wrapper > section.docx:hover) {
  box-shadow: 0 12px 48px rgba(0, 0, 0, 0.12), 0 0 2px rgba(0,0,0,0.05) !important;
}

.loading-state, .error-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 100%;
  color: #666666;
  gap: 16px;
  font-size: 14px;
}

.spinner {
  animation: rotate 2s linear infinite;
  width: 48px;
  height: 48px;
}

.spinner .path {
  stroke: #2b579a; /* Word 蓝 */
  stroke-linecap: round;
  animation: dash 1.5s ease-in-out infinite;
}

.error-icon {
  width: 48px;
  height: 48px;
  color: #f87171; /* 与全站错误红一致 */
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
