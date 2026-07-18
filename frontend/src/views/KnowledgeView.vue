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
import ConfirmModal from '@/components/ui/ConfirmModal.vue';
import { toast } from '@/utils/toast';
import { PhTrash } from '@phosphor-icons/vue';

const router = useRouter();

// State
const kbs = ref([]);
const activeKbId = ref(null);
const activeKb = ref(null);
const documents = ref([]);
const isKbLoading = ref(false);
const isDocLoading = ref(false);
const showCreateModal = ref(false);
const pendingDeleteKbId = ref(null);  // 待确认删除的知识库 id
const pendingDeleteDocId = ref(null); // 待确认删除的文档 id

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
    toast.error('加载知识库失败: ' + err.message);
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
    toast.error('创建失败: ' + err.message);
  }
}

// Delete KB
function handleDeleteKb(kbId) {
  pendingDeleteKbId.value = kbId;
}

async function confirmDeleteKb() {
  const kbId = pendingDeleteKbId.value;
  pendingDeleteKbId.value = null;
  try {
    await deleteKnowledgeBase(kbId);
    if (activeKbId.value === kbId) {
      activeKbId.value = null;
      activeKb.value = null;
      documents.value = [];
    }
    await fetchKBs();
  } catch (err) {
    toast.error('删除失败: ' + err.message);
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
    toast.error('上传失败: ' + err.message);
  }
}

// Delete Doc
function handleDeleteDoc(docId) {
  pendingDeleteDocId.value = docId;
}

async function confirmDeleteDoc() {
  const docId = pendingDeleteDocId.value;
  pendingDeleteDocId.value = null;
  try {
    await deleteDocument(activeKbId.value, docId);
    await fetchDocuments();
    await fetchKBsSilently();
  } catch (err) {
    toast.error('删除失败: ' + err.message);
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

    <!-- 删除知识库确认 -->
    <ConfirmModal
      v-if="pendingDeleteKbId"
      title="删除知识库"
      description="确定删除此知识库吗？其下所有文档和向量数据将被永久删除！"
      confirm-text="确认删除"
      @close="pendingDeleteKbId = null"
      @confirm="confirmDeleteKb"
    >
      <template #icon><PhTrash :size="24" weight="fill" /></template>
    </ConfirmModal>

    <!-- 删除文档确认 -->
    <ConfirmModal
      v-if="pendingDeleteDocId"
      title="删除文档"
      description="确定删除此文档吗？其向量数据将被一并清除。"
      confirm-text="确认删除"
      @close="pendingDeleteDocId = null"
      @confirm="confirmDeleteDoc"
    >
      <template #icon><PhTrash :size="24" weight="fill" /></template>
    </ConfirmModal>
  </div>
</template>

<style scoped>
.knowledge-layout {
  display: flex;
  height: 100vh;
  width: 100vw;
  background: radial-gradient(circle at top right, rgba(220, 245, 117, 0.03), transparent 40%), 
              radial-gradient(circle at bottom left, rgba(255, 255, 255, 0.02), transparent 40%),
              #09090b;
  color: #fff;
  overflow: hidden;
  padding: 1.5rem;
  gap: 1.5rem;
  font-family: var(--font-sans);
}

/* 左侧栏 - Glass Panel */
.kb-sidebar {
  width: 320px;
  background: rgba(20, 20, 25, 0.5);
  backdrop-filter: blur(20px);
  -webkit-backdrop-filter: blur(20px);
  border: 1px solid rgba(255, 255, 255, 0.05);
  border-radius: 24px;
  display: flex;
  flex-direction: column;
  box-shadow: 0 16px 40px rgba(0, 0, 0, 0.2);
  flex-shrink: 0;
  animation: slideInLeft 0.6s cubic-bezier(0.16, 1, 0.3, 1);
}

@keyframes slideInLeft {
  from { opacity: 0; transform: translateX(-20px); }
  to { opacity: 1; transform: translateX(0); }
}

.sidebar-header {
  height: 72px;
  display: flex;
  align-items: center;
  padding: 0 1.25rem;
  border-bottom: 1px solid rgba(255, 255, 255, 0.05);
  gap: 12px;
}

.back-btn, .add-btn {
  background: transparent;
  border: 1px solid transparent;
  color: rgba(255, 255, 255, 0.6);
  cursor: pointer;
  padding: 8px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.3s ease;
}

.back-btn:hover, .add-btn:hover {
  background-color: rgba(255, 255, 255, 0.05);
  color: #fff;
  border-color: rgba(255, 255, 255, 0.1);
}

.add-btn:hover {
  color: var(--accent);
  border-color: rgba(220, 245, 117, 0.2);
  background-color: rgba(220, 245, 117, 0.05);
}

.title {
  flex: 1;
  font-weight: 600;
  font-size: 1rem;
  letter-spacing: -0.01em;
  color: #fff;
}

.kb-list {
  flex: 1;
  overflow-y: auto;
  padding: 1rem;
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
}

/* 自定义滚动条 */
.kb-list::-webkit-scrollbar, .doc-list-container::-webkit-scrollbar {
  width: 4px;
}
.kb-list::-webkit-scrollbar-thumb, .doc-list-container::-webkit-scrollbar-thumb {
  background: rgba(255, 255, 255, 0.1);
  border-radius: 4px;
}

.empty-state, .loading-state {
  padding: 2rem;
  text-align: center;
  color: rgba(255, 255, 255, 0.4);
  font-size: 0.875rem;
}

.kb-item {
  display: flex;
  align-items: center;
  padding: 1rem;
  border-radius: 16px;
  cursor: pointer;
  transition: all 0.3s cubic-bezier(0.16, 1, 0.3, 1);
  border: 1px solid transparent;
  background: transparent;
  position: relative;
  overflow: hidden;
}

.kb-item:hover {
  background-color: rgba(255, 255, 255, 0.03);
  transform: translateY(-1px);
}

.kb-item.active {
  background-color: rgba(220, 245, 117, 0.05);
  border-color: rgba(220, 245, 117, 0.2);
}

.kb-item.active::before {
  content: '';
  position: absolute;
  left: 0;
  top: 50%;
  transform: translateY(-50%);
  width: 3px;
  height: 40%;
  background: var(--accent);
  border-radius: 0 4px 4px 0;
}

.kb-item-info {
  flex: 1;
  overflow: hidden;
}

.kb-name {
  font-weight: 600;
  font-size: 0.875rem;
  margin-bottom: 0.25rem;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  color: #fff;
}

.kb-desc {
  font-size: 0.75rem;
  color: rgba(255, 255, 255, 0.5);
}

.delete-btn {
  background: none;
  border: none;
  color: rgba(255, 255, 255, 0.3);
  cursor: pointer;
  padding: 8px;
  border-radius: 8px;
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

/* 右侧内容区 - Glass Panel */
.kb-content {
  flex: 1;
  background: rgba(20, 20, 25, 0.4);
  backdrop-filter: blur(20px);
  -webkit-backdrop-filter: blur(20px);
  border: 1px solid rgba(255, 255, 255, 0.05);
  border-radius: 24px;
  display: flex;
  flex-direction: column;
  box-shadow: 0 16px 40px rgba(0, 0, 0, 0.2);
  animation: slideInRight 0.6s cubic-bezier(0.16, 1, 0.3, 1);
  animation-fill-mode: both;
  animation-delay: 0.1s;
}

@keyframes slideInRight {
  from { opacity: 0; transform: translateX(20px); }
  to { opacity: 1; transform: translateX(0); }
}

.content-header {
  padding: 2.5rem 3rem 2rem;
  border-bottom: 1px solid rgba(255, 255, 255, 0.05);
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
}

.header-info h2 {
  margin: 0 0 0.5rem 0;
  font-size: 2rem;
  font-weight: 700;
  letter-spacing: -0.03em;
  text-shadow: 0 2px 12px rgba(0,0,0,0.5);
}

.header-info .desc {
  margin: 0;
  color: rgba(255, 255, 255, 0.6);
  font-size: 0.875rem;
}

.upload-btn {
  display: flex;
  align-items: center;
  gap: 8px;
  background: var(--accent);
  color: var(--accent-fg);
  border: none;
  padding: 0.75rem 1.25rem;
  border-radius: 12px;
  font-size: 0.875rem;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.3s cubic-bezier(0.16, 1, 0.3, 1);
}

.upload-btn:hover {
  transform: translateY(-2px);
  background: #e6ff7a;
}
.upload-btn:active {
  transform: translateY(0);
}

.hidden-input {
  display: none;
}

.doc-list-container {
  flex: 1;
  padding: 1.5rem 3rem;
  overflow-y: auto;
}

/* 表格重构为卡片流 */
.doc-table {
  width: 100%;
  border-collapse: separate;
  border-spacing: 0 0.5rem;
  font-size: 0.875rem;
}

.doc-table th {
  text-align: left;
  padding: 0 1.25rem 0.5rem;
  color: rgba(255, 255, 255, 0.4);
  font-weight: 600;
  font-size: 0.75rem;
  text-transform: uppercase;
  letter-spacing: 0.05em;
  border: none;
}

.doc-table td {
  padding: 1rem 1.25rem;
  background: rgba(255, 255, 255, 0.02);
  border: 1px solid transparent;
  color: rgba(255, 255, 255, 0.8);
  transition: background 0.3s, border-color 0.3s;
}

.doc-table tbody tr {
  transition: transform 0.3s cubic-bezier(0.16, 1, 0.3, 1);
}

.doc-table tbody tr:hover td {
  background: rgba(255, 255, 255, 0.05);
  border-color: rgba(255, 255, 255, 0.1);
}
.doc-table tbody tr:hover {
  transform: translateY(-1px);
}

/* 圆角处理 */
.doc-table td:first-child { border-radius: 12px 0 0 12px; border-left: 1px solid rgba(255,255,255,0.05); border-top: 1px solid rgba(255,255,255,0.05); border-bottom: 1px solid rgba(255,255,255,0.05); }
.doc-table td:last-child { border-radius: 0 12px 12px 0; border-right: 1px solid rgba(255,255,255,0.05); border-top: 1px solid rgba(255,255,255,0.05); border-bottom: 1px solid rgba(255,255,255,0.05); }
.doc-table td:not(:first-child):not(:last-child) { border-top: 1px solid rgba(255,255,255,0.05); border-bottom: 1px solid rgba(255,255,255,0.05); }


.filename {
  display: flex;
  align-items: center;
  gap: 12px;
  font-weight: 500;
  color: #fff;
}

.status-badge {
  display: inline-flex;
  align-items: center;
  padding: 4px 10px;
  border-radius: 20px;
  font-size: 0.6875rem;
  font-weight: 600;
  letter-spacing: 0.02em;
  text-transform: uppercase;
}

.status-badge.processing { background: rgba(59, 130, 246, 0.1); color: #60a5fa; border: 1px solid rgba(59, 130, 246, 0.2); }
.status-badge.ready { background: rgba(220, 245, 117, 0.1); color: var(--accent); border: 1px solid rgba(220, 245, 117, 0.2); }
.status-badge.failed { background: rgba(239, 68, 68, 0.1); color: #f87171; border: 1px solid rgba(239, 68, 68, 0.2); }

.error-msg {
  font-size: 0.75rem;
  color: #f87171;
  margin-top: 6px;
  max-width: 200px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  opacity: 0.8;
}

.action-btn {
  background: none;
  border: none;
  cursor: pointer;
  font-size: 0.875rem;
  font-weight: 500;
  padding: 6px 12px;
  border-radius: 6px;
  transition: all 0.2s;
}

.text-danger { color: rgba(248, 113, 113, 0.8); }
.text-danger:hover { color: #f87171; background: rgba(248, 113, 113, 0.1); }

.empty-docs {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 60%;
  color: rgba(255, 255, 255, 0.4);
  gap: 1.5rem;
}

.empty-docs svg {
  color: rgba(255, 255, 255, 0.1);
  filter: drop-shadow(0 0 20px rgba(255,255,255,0.05));
}

.empty-docs p {
  font-size: 1rem;
  letter-spacing: -0.01em;
}

.upload-btn-outline {
  background: transparent;
  border: 1px solid rgba(255, 255, 255, 0.2);
  color: #fff;
  padding: 0.625rem 1.25rem;
  border-radius: 10px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.3s;
}

.upload-btn-outline:hover {
  background: rgba(255, 255, 255, 0.05);
  border-color: rgba(255, 255, 255, 0.4);
}

.select-kb-hint {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  color: rgba(255, 255, 255, 0.3);
  font-size: 1rem;
  letter-spacing: -0.01em;
}

/* 模态框 - Glassmorphism */
.modal-overlay {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.6);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 100;
  backdrop-filter: blur(12px);
  -webkit-backdrop-filter: blur(12px);
  animation: fadeIn 0.3s ease;
}

@keyframes fadeIn {
  from { opacity: 0; }
  to { opacity: 1; }
}

.modal-content {
  background: rgba(25, 25, 30, 0.8);
  backdrop-filter: blur(24px);
  -webkit-backdrop-filter: blur(24px);
  width: 440px;
  border-radius: 20px;
  padding: 2rem;
  border: 1px solid rgba(255, 255, 255, 0.1);
  box-shadow: 0 24px 48px rgba(0,0,0,0.5), inset 0 1px 0 rgba(255,255,255,0.05);
  transform: translateY(0);
  animation: modalSlideUp 0.4s cubic-bezier(0.16, 1, 0.3, 1);
}

@keyframes modalSlideUp {
  from { opacity: 0; transform: translateY(20px) scale(0.98); }
  to { opacity: 1; transform: translateY(0) scale(1); }
}

.modal-content h3 {
  margin: 0 0 1.5rem 0;
  font-size: 1.25rem;
  font-weight: 600;
  color: #fff;
}

.form-group {
  margin-bottom: 1.25rem;
}

.form-group label {
  display: block;
  margin-bottom: 0.5rem;
  font-size: 0.875rem;
  color: rgba(255, 255, 255, 0.6);
  font-weight: 500;
}

.form-group input, .form-group textarea {
  width: 100%;
  padding: 0.875rem 1rem;
  border-radius: 12px;
  border: 1px solid rgba(255, 255, 255, 0.1);
  background: rgba(0, 0, 0, 0.2);
  color: #fff;
  font-size: 0.875rem;
  outline: none;
  transition: all 0.3s;
  font-family: inherit;
}

.form-group input::placeholder, .form-group textarea::placeholder {
  color: rgba(255, 255, 255, 0.2);
}

.form-group input:focus, .form-group textarea:focus {
  border-color: rgba(220, 245, 117, 0.5);
  background: rgba(0, 0, 0, 0.4);
  box-shadow: 0 0 0 2px rgba(220, 245, 117, 0.1);
}

.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 2rem;
}

.cancel-btn {
  background: transparent;
  border: 1px solid rgba(255, 255, 255, 0.1);
  color: rgba(255, 255, 255, 0.8);
  padding: 0.625rem 1.25rem;
  border-radius: 10px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.2s;
}
.cancel-btn:hover {
  background: rgba(255, 255, 255, 0.05);
  color: #fff;
}

.submit-btn {
  background: var(--accent);
  border: none;
  color: var(--accent-fg);
  padding: 0.625rem 1.25rem;
  border-radius: 10px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.2s;
}
.submit-btn:hover:not(:disabled) {
  background: #e6ff7a;
  transform: translateY(-1px);
}
.submit-btn:disabled {
  opacity: 0.3;
  cursor: not-allowed;
}
</style>

