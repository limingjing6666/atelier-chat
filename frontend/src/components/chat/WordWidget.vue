<script setup>
const props = defineProps({
  filename: { type: String, required: true }, // e.g., '检讨书.docx'
  url: { type: String, required: true }       // e.g., 'http://localhost:8080/files/xxx.docx'
});

const emit = defineEmits(['preview']);

const handleDownload = (url, filename) => {
  // If the backend runs on a different port in dev, we should use the API base URL.
  // Since the URL might be a relative path like `/files/...`, we prefix it with the API base or just use it if it's full.
  const fullUrl = url.startsWith('http') ? url : `http://localhost:8080${url}`;
  
  const link = document.createElement('a');
  link.href = fullUrl;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
};

const handlePreview = () => {
  const fullUrl = props.url.startsWith('http') ? props.url : `http://localhost:8080${props.url}`;
  emit('preview', fullUrl);
};
</script>

<template>
  <div class="word-widget" @click="handlePreview" role="button" title="点击预览文档">
    <div class="doc-info">
      <!-- 精致版深色适配 Word 图标 -->
      <div class="icon-box">
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 48 48" class="word-icon">
          <path d="M8 6C8 3.79086 9.79086 2 12 2H28.1716C29.2324 2 30.25 2.42143 31 3.17157L40.8284 13C41.5786 13.75 42 14.7676 42 15.8284V42C42 44.2091 40.2091 46 38 46H12C9.79086 46 8 44.2091 8 42V6Z" fill="#185abd"/>
          <path d="M28 2V12C28 14.2091 29.7909 16 32 16H42L28 2Z" fill="#3a7cec"/>
          <!-- W 标志 -->
          <path d="M15 22L17.5 32L21 24.5L24.5 32L27 22" fill="none" stroke="white" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/>
          <!-- 装饰线条 -->
          <rect x="31" y="24" width="7" height="2" rx="1" fill="#80aef8"/>
          <rect x="31" y="29" width="7" height="2" rx="1" fill="#80aef8"/>
        </svg>
      </div>
      
      <!-- 文件名 -->
      <div class="text-box">
        <div class="filename" :title="filename">{{ filename }}</div>
        <div class="file-type">Microsoft Word 文档</div>
      </div>
    </div>

    <!-- 独立的小型下载按钮 -->
    <button class="download-btn" @click.stop="handleDownload(url, filename)" title="下载文件">
      <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="action-icon">
        <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path>
        <polyline points="7 10 12 15 17 10"></polyline>
        <line x1="12" y1="15" x2="12" y2="3"></line>
      </svg>
    </button>
  </div>
</template>

<style scoped>
.word-widget {
  display: flex;
  justify-content: space-between;
  align-items: center;
  background-color: rgba(255, 255, 255, 0.04);
  border: 1px solid rgba(255, 255, 255, 0.08);
  border-radius: 12px;
  padding: 12px 14px;
  width: 320px;
  margin-top: 8px;
  margin-bottom: 4px;
  cursor: pointer;
  transition: all 0.2s ease;
}

.word-widget:hover {
  background-color: rgba(255, 255, 255, 0.08);
  border-color: rgba(255, 255, 255, 0.15);
}

.doc-info {
  display: flex;
  align-items: center;
  gap: 12px;
  flex: 1;
  min-width: 0;
}

.icon-box {
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.word-icon {
  width: 38px;
  height: 38px;
}

.text-box {
  display: flex;
  flex-direction: column;
  min-width: 0; /* 配合 ellipsis */
}

.filename {
  font-size: 15px;
  font-weight: 500;
  color: var(--fg, #ffffff);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  margin-bottom: 2px;
}

.file-type {
  font-size: 12px;
  color: var(--fg-muted, #8e8e93);
}

.download-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 8px;
  background-color: transparent;
  border: 1px solid rgba(255, 255, 255, 0.1);
  color: var(--fg-muted, #a1a1a6);
  cursor: pointer;
  transition: all 0.2s ease;
  flex-shrink: 0;
  margin-left: 8px;
}

.download-btn:hover {
  background-color: rgba(255, 255, 255, 0.1);
  color: var(--fg, #ffffff);
  border-color: rgba(255, 255, 255, 0.2);
  transform: scale(1.05);
}

.action-icon {
  width: 16px;
  height: 16px;
}
</style>
