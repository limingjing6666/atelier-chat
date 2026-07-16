<script setup>
import { ref, onMounted, onUnmounted } from 'vue';
import { useRouter } from 'vue-router';
import {
  listKnowledgeBases,
  createKnowledgeBase,
  deleteKnowledgeBase,
  listDocuments,
  uploadDocument,
  deleteDocument
} from '@/api/kb';

const router = useRouter();

// State
const kbs = ref([]);
const activeKbId = ref(null);
const activeKb = ref(null);
const documents = ref([]);
const isKbLoading = ref(false);
const isDocLoading = ref(false);
const showCreateModal = ref(false);

// Form
const newKbName = ref('');
const newKbDesc = ref('');

let pollInterval = null;

// Fetch KBs
async function fetchKBs() {
  isKbLoading.value = true;
  try {
    kbs.value = await listKnowledgeBases();
    if (kbs.value.length > 0 && !activeKbId.value) {
      selectKb(kbs.value[0].id);
    }
  } catch (err) {
    alert('加载知识库失败: ' + err.message);
  } finally {
    isKbLoading.value = false;
  }
}

// Fetch KBs Silently (to update counts)
async function fetchKBsSilently() {
  try {
    const freshKbs = await listKnowledgeBases();
    kbs.value = freshKbs;
    if (activeKbId.value) {
      activeKb.value = kbs.value.find(k => k.id === activeKbId.value) || null;
    }
  } catch (err) {
    // ignore
  }
}

// Select KB
async function selectKb(kbId) {
  activeKbId.value = kbId;
  activeKb.value = kbs.value.find(k => k.id === kbId) || null;
  await fetchDocuments();
}

// Fetch Docs
async function fetchDocuments() {
  if (!activeKbId.value) return;
  isDocLoading.value = true;
  try {
    documents.value = await listDocuments(activeKbId.value);
    
    // 如果有正在 PROCESSING 的，启动轮询
    const hasProcessing = documents.value.some(d => d.status === 'PROCESSING');
    if (hasProcessing && !pollInterval) {
      pollInterval = setInterval(fetchDocumentsSilently, 3000);
    } else if (!hasProcessing && pollInterval) {
      clearInterval(pollInterval);
      pollInterval = null;
      await fetchKBsSilently();
    }
    
  } catch (err) {
    console.error('加载文档失败:', err);
  } finally {
    isDocLoading.value = false;
  }
}

// Fetch without loading spinner (for polling)
async function fetchDocumentsSilently() {
  if (!activeKbId.value) return;
  try {
    documents.value = await listDocuments(activeKbId.value);
    const hasProcessing = documents.value.some(d => d.status === 'PROCESSING');
    if (!hasProcessing && pollInterval) {
      clearInterval(pollInterval);
      pollInterval = null;
      await fetchKBsSilently();
    }
  } catch (err) {
    // Ignore errors during polling
  }
}

// Create KB
async function handleCreateKb() {
  if (!newKbName.value.trim()) return;
  try {
    await createKnowledgeBase(newKbName.value, newKbDesc.value);
    showCreateModal.value = false;
    newKbName.value = '';
    newKbDesc.value = '';
    await fetchKBs();
  } catch (err) {
    alert('创建失败: ' + err.message);
  }
}

// Delete KB
async function handleDeleteKb(kbId) {
  if (!confirm('确定删除此知识库吗？其下所有文档和向量数据将被永久删除！')) return;
  try {
    await deleteKnowledgeBase(kbId);
    if (activeKbId.value === kbId) {
      activeKbId.value = null;
      activeKb.value = null;
      documents.value = [];
    }
    await fetchKBs();
  } catch (err) {
    alert('删除失败: ' + err.message);
  }
}

// Upload Doc
const fileInput = ref(null);
function triggerUpload() {
  fileInput.value?.click();
}

async function onFileSelected(event) {
  const file = event.target.files[0];
  if (!file) return;
  if (!activeKbId.value) return;
  
  try {
    await uploadDocument(activeKbId.value, file);
    // 重置 input
    event.target.value = '';
    await fetchDocuments();
  } catch (err) {
    alert('上传失败: ' + err.message);
  }
}

// Delete Doc
async function handleDeleteDoc(docId) {
  if (!confirm('确定删除此文档吗？')) return;
  try {
    await deleteDocument(activeKbId.value, docId);
    await fetchDocuments();
    await fetchKBsSilently();
  } catch (err) {
    alert('删除失败: ' + err.message);
  }
}

function formatDate(iso) {
  if (!iso) return '-';
  const d = new Date(iso);
  return d.toLocaleString();
}

function formatSize(bytes) {
  if (bytes < 1024) return bytes + ' B';
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB';
  return (bytes / (1024 * 1024)).toFixed(1) + ' MB';
}

onMounted(() => {
  fetchKBs();
});

onUnmounted(() => {
  if (pollInterval) {
    clearInterval(pollInterval);
  }
});
</script>

<template>
  <div class="knowledge-layout">
    <!-- 左侧栏 -->
    <aside class="kb-sidebar">
      <div class="sidebar-header">
        <button class="back-btn" @click="router.push('/')" title="返回对话">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <line x1="19" y1="12" x2="5" y2="12"></line>
            <polyline points="12 19 5 12 12 5"></polyline>
          </svg>
        </button>
        <span class="title">知识库管理</span>
        <button class="add-btn" @click="showCreateModal = true" title="新建知识库">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <line x1="12" y1="5" x2="12" y2="19"></line>
            <line x1="5" y1="12" x2="19" y2="12"></line>
          </svg>
        </button>
      </div>

      <div class="kb-list" v-if="!isKbLoading">
        <div v-if="kbs.length === 0" class="empty-state">
          暂无知识库，点击右上角 + 创建
        </div>
        <div
          v-for="kb in kbs"
          :key="kb.id"
          class="kb-item"
          :class="{ active: kb.id === activeKbId }"
          @click="selectKb(kb.id)"
        >
          <div class="kb-item-info">
            <div class="kb-name">{{ kb.name }}</div>
            <div class="kb-desc">{{ kb.documentCount }} 个文档</div>
          </div>
          <button class="delete-btn" @click.stop="handleDeleteKb(kb.id)" title="删除">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
              <polyline points="3 6 5 6 21 6"></polyline>
              <path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"></path>
            </svg>
          </button>
        </div>
      </div>
      <div v-else class="loading-state">加载中...</div>
    </aside>

    <!-- 右侧内容区 -->
    <main class="kb-content">
      <template v-if="activeKb">
        <div class="content-header">
          <div class="header-info">
            <h2>{{ activeKb.name }}</h2>
            <p class="desc">{{ activeKb.description || '无描述' }}</p>
          </div>
          <button class="upload-btn" @click="triggerUpload">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
              <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path>
              <polyline points="17 8 12 3 7 8"></polyline>
              <line x1="12" y1="3" x2="12" y2="15"></line>
            </svg>
            上传文档
          </button>
          <input type="file" ref="fileInput" class="hidden-input" @change="onFileSelected" accept=".txt,.md,.java,.py,.json,.xml,.csv,.pdf,.doc,.docx,.xls,.xlsx,.ppt,.pptx" />
        </div>

        <div class="doc-list-container">
          <table class="doc-table" v-if="documents.length > 0">
            <thead>
              <tr>
                <th>文档名称</th>
                <th>大小</th>
                <th>状态</th>
                <th>块数</th>
                <th>上传时间</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="doc in documents" :key="doc.id">
                <td class="filename">
                  <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <path d="M13 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z"></path>
                    <polyline points="13 2 13 9 20 9"></polyline>
                  </svg>
                  {{ doc.fileName }}
                </td>
                <td>{{ formatSize(doc.fileSize) }}</td>
                <td>
                  <span class="status-badge" :class="doc.status.toLowerCase()">
                    {{ doc.status === 'PROCESSING' ? '解析中...' : doc.status === 'READY' ? '已就绪' : '失败' }}
                  </span>
                  <div v-if="doc.status === 'FAILED'" class="error-msg" :title="doc.errorMessage">
                    {{ doc.errorMessage }}
                  </div>
                </td>
                <td>{{ doc.chunkCount }}</td>
                <td>{{ formatDate(doc.createTime) }}</td>
                <td>
                  <button class="action-btn text-danger" @click="handleDeleteDoc(doc.id)">删除</button>
                </td>
              </tr>
            </tbody>
          </table>
          
          <div v-else-if="!isDocLoading" class="empty-docs">
            <svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
              <path d="M13 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z"></path>
              <polyline points="13 2 13 9 20 9"></polyline>
            </svg>
            <p>该知识库还没有文档</p>
            <button class="upload-btn-outline" @click="triggerUpload">立即上传</button>
          </div>
        </div>
      </template>

      <div v-else-if="!isKbLoading && kbs.length > 0" class="select-kb-hint">
        请在左侧选择一个知识库
      </div>
    </main>

    <!-- 新建知识库弹窗 -->
    <div class="modal-overlay" v-if="showCreateModal" @click.self="showCreateModal = false">
      <div class="modal-content">
        <h3>新建知识库</h3>
        <div class="form-group">
          <label>名称</label>
          <input type="text" v-model="newKbName" placeholder="例如: 前端开发规范" @keyup.enter="handleCreateKb" autofocus />
        </div>
        <div class="form-group">
          <label>描述</label>
          <textarea v-model="newKbDesc" placeholder="选填，一句话描述该知识库的用途" rows="3"></textarea>
        </div>
        <div class="modal-actions">
          <button class="cancel-btn" @click="showCreateModal = false">取消</button>
          <button class="submit-btn" :disabled="!newKbName.trim()" @click="handleCreateKb">创建</button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.knowledge-layout {
  display: flex;
  height: 100vh;
  width: 100vw;
  background-color: var(--bg-primary);
  color: var(--text-primary);
  overflow: hidden;
}

/* 左侧栏 */
.kb-sidebar {
  width: 280px;
  background-color: var(--bg-secondary);
  border-right: 1px solid var(--border-color);
  display: flex;
  flex-direction: column;
}

.sidebar-header {
  height: 60px;
  display: flex;
  align-items: center;
  padding: 0 16px;
  border-bottom: 1px solid var(--border-color);
  gap: 12px;
}

.back-btn, .add-btn {
  background: none;
  border: none;
  color: var(--text-secondary);
  cursor: pointer;
  padding: 6px;
  border-radius: 6px;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.2s;
}

.back-btn:hover, .add-btn:hover {
  background-color: rgba(255, 255, 255, 0.05);
  color: var(--text-primary);
}

.title {
  flex: 1;
  font-weight: 600;
  font-size: 15px;
}

.kb-list {
  flex: 1;
  overflow-y: auto;
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.empty-state, .loading-state {
  padding: 20px;
  text-align: center;
  color: var(--text-secondary);
  font-size: 14px;
}

.kb-item {
  display: flex;
  align-items: center;
  padding: 12px;
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.2s;
  border: 1px solid transparent;
}

.kb-item:hover {
  background-color: rgba(255, 255, 255, 0.03);
}

.kb-item.active {
  background-color: rgba(255, 255, 255, 0.06);
  border-color: var(--border-color);
}

.kb-item-info {
  flex: 1;
  overflow: hidden;
}

.kb-name {
  font-weight: 500;
  font-size: 14px;
  margin-bottom: 4px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.kb-desc {
  font-size: 12px;
  color: var(--text-secondary);
}

.delete-btn {
  background: none;
  border: none;
  color: var(--text-secondary);
  cursor: pointer;
  padding: 6px;
  border-radius: 4px;
  opacity: 0;
  transition: all 0.2s;
}

.kb-item:hover .delete-btn {
  opacity: 1;
}

.delete-btn:hover {
  color: #f87171;
  background-color: rgba(248, 113, 113, 0.1);
}

/* 右侧内容区 */
.kb-content {
  flex: 1;
  display: flex;
  flex-direction: column;
  background-color: var(--bg-primary);
}

.content-header {
  padding: 32px 40px;
  border-bottom: 1px solid var(--border-color);
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
}

.header-info h2 {
  margin: 0 0 8px 0;
  font-size: 24px;
  font-weight: 600;
}

.header-info .desc {
  margin: 0;
  color: var(--text-secondary);
  font-size: 14px;
}

.upload-btn {
  display: flex;
  align-items: center;
  gap: 8px;
  background-color: var(--accent);
  color: white;
  border: none;
  padding: 10px 16px;
  border-radius: 8px;
  font-size: 14px;
  font-weight: 500;
  cursor: pointer;
  transition: opacity 0.2s;
}

.upload-btn:hover {
  opacity: 0.9;
}

.hidden-input {
  display: none;
}

.doc-list-container {
  flex: 1;
  padding: 20px 40px;
  overflow-y: auto;
}

.doc-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 14px;
}

.doc-table th {
  text-align: left;
  padding: 12px 16px;
  color: var(--text-secondary);
  font-weight: 500;
  border-bottom: 1px solid var(--border-color);
}

.doc-table td {
  padding: 16px;
  border-bottom: 1px solid var(--border-color);
  color: var(--text-primary);
}

.filename {
  display: flex;
  align-items: center;
  gap: 12px;
  font-weight: 500;
}

.status-badge {
  display: inline-block;
  padding: 4px 8px;
  border-radius: 4px;
  font-size: 12px;
  font-weight: 500;
}

.status-badge.processing { background-color: rgba(59, 130, 246, 0.1); color: #60a5fa; }
.status-badge.ready { background-color: rgba(16, 185, 129, 0.1); color: #34d399; }
.status-badge.failed { background-color: rgba(239, 68, 68, 0.1); color: #f87171; }

.error-msg {
  font-size: 12px;
  color: #f87171;
  margin-top: 4px;
  max-width: 200px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.action-btn {
  background: none;
  border: none;
  cursor: pointer;
  font-size: 14px;
  font-weight: 500;
}

.text-danger { color: #f87171; }
.text-danger:hover { text-decoration: underline; }

.empty-docs {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 300px;
  color: var(--text-secondary);
  gap: 16px;
}

.upload-btn-outline {
  background: transparent;
  border: 1px solid var(--border-color);
  color: var(--text-primary);
  padding: 8px 16px;
  border-radius: 6px;
  cursor: pointer;
  transition: background 0.2s;
}

.upload-btn-outline:hover {
  background: rgba(255, 255, 255, 0.05);
}

.select-kb-hint {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--text-secondary);
  font-size: 16px;
}

/* 模态框 */
.modal-overlay {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.5);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 100;
  backdrop-filter: blur(2px);
}

.modal-content {
  background: var(--bg-secondary);
  width: 400px;
  border-radius: 12px;
  padding: 24px;
  border: 1px solid var(--border-color);
  box-shadow: 0 10px 25px rgba(0,0,0,0.5);
}

.modal-content h3 {
  margin: 0 0 20px 0;
}

.form-group {
  margin-bottom: 16px;
}

.form-group label {
  display: block;
  margin-bottom: 8px;
  font-size: 14px;
  color: var(--text-secondary);
}

.form-group input, .form-group textarea {
  width: 100%;
  padding: 10px 12px;
  border-radius: 6px;
  border: 1px solid var(--border-color);
  background: var(--bg-primary);
  color: var(--text-primary);
  font-size: 14px;
  outline: none;
}

.form-group input:focus, .form-group textarea:focus {
  border-color: var(--accent);
}

.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 24px;
}

.cancel-btn {
  background: transparent;
  border: 1px solid var(--border-color);
  color: var(--text-primary);
  padding: 8px 16px;
  border-radius: 6px;
  cursor: pointer;
}

.submit-btn {
  background: var(--accent);
  border: none;
  color: white;
  padding: 8px 16px;
  border-radius: 6px;
  cursor: pointer;
}

.submit-btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}
</style>
