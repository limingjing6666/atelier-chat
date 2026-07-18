<script setup>
import { ref, onMounted } from 'vue';
import { listSouls, createSoul, updateSoul, deleteSoul } from '@/api/souls';
import { PhX, PhPlus, PhTrash, PhFloppyDisk } from '@phosphor-icons/vue';
import ConfirmModal from '@/components/ui/ConfirmModal.vue';
import { toast } from '@/utils/toast';

const emit = defineEmits(['close']);

const souls = ref([]);
const isLoading = ref(false);

const activeSoulId = ref(null);
const editForm = ref({ name: '', content: '' });
const isSaving = ref(false);
const pendingDeleteId = ref(null); // 待确认删除的 soul id

async function loadSouls() {
  isLoading.value = true;
  try {
    souls.value = await listSouls();
  } catch (e) {
    console.error(e);
  } finally {
    isLoading.value = false;
  }
}

onMounted(() => {
  loadSouls();
});

function selectSoul(s) {
  activeSoulId.value = s.id;
  editForm.value = { name: s.name, content: s.content };
}

function startNewSoul() {
  activeSoulId.value = 'new';
  editForm.value = { name: '', content: '' };
}

async function saveSoul() {
  if (!editForm.value.name || !editForm.value.content) {
    toast.info('Name and content are required');
    return;
  }
  isSaving.value = true;
  try {
    if (activeSoulId.value === 'new' || !activeSoulId.value) {
      await createSoul(editForm.value.name, editForm.value.content);
    } else {
      await updateSoul(activeSoulId.value, editForm.value.name, editForm.value.content);
    }
    await loadSouls();
    // 默认回到新增状态
    startNewSoul();
  } catch (e) {
    toast.error('Save failed: ' + e.message);
  } finally {
    isSaving.value = false;
  }
}

function removeSoul(id) {
  pendingDeleteId.value = id;
}

async function confirmRemoveSoul() {
  const id = pendingDeleteId.value;
  pendingDeleteId.value = null;
  try {
    await deleteSoul(id);
    if (activeSoulId.value === id) {
      startNewSoul();
    }
    await loadSouls();
  } catch (e) {
    toast.error('Delete failed: ' + e.message);
  }
}
</script>

<template>
  <div class="modal-overlay" @click.self="emit('close')">
    <div class="modal-content">
      <div class="modal-header">
        <h2>Personality Souls</h2>
        <button class="close-btn" @click="emit('close')">
          <PhX :size="20" />
        </button>
      </div>

      <div class="modal-body">
        <!-- 左侧列表 -->
        <div class="soul-list-panel">
          <button class="new-soul-btn" @click="startNewSoul" :class="{ active: activeSoulId === 'new' }">
            <PhPlus :size="16" /> Create New Soul
          </button>
          
          <div class="list-container">
            <div v-if="isLoading" class="loading-msg">Loading...</div>
            <div v-else-if="souls.length === 0" class="empty-msg">No custom souls yet.</div>
            
            <div 
              v-for="s in souls" 
              :key="s.id"
              class="soul-list-item"
              :class="{ active: activeSoulId === s.id }"
              @click="selectSoul(s)"
            >
              <div class="soul-name">{{ s.name }}</div>
              <button class="delete-icon-btn" @click.stop="removeSoul(s.id)" title="Delete">
                <PhTrash :size="14" />
              </button>
            </div>
          </div>
        </div>

        <!-- 右侧编辑区 -->
        <div class="soul-edit-panel">
          <div class="form-group">
            <label>Name</label>
            <input type="text" v-model="editForm.name" placeholder="e.g. Grumpy Senior Dev" />
          </div>
          <div class="form-group flex-1">
            <label>System Prompt (Content)</label>
            <textarea 
              v-model="editForm.content" 
              placeholder="e.g. You are a highly experienced but very grumpy senior developer..."
            ></textarea>
          </div>
          <div class="form-actions">
            <button class="save-btn" @click="saveSoul" :disabled="isSaving">
              <PhFloppyDisk :size="16" />
              {{ isSaving ? 'Saving...' : 'Save Soul' }}
            </button>
          </div>
        </div>
      </div>
    </div>

    <ConfirmModal
      v-if="pendingDeleteId"
      title="Delete Soul"
      description="Are you sure you want to delete this soul? This action cannot be undone."
      confirm-text="Delete"
      @close="pendingDeleteId = null"
      @confirm="confirmRemoveSoul"
    >
      <template #icon><PhTrash :size="24" weight="fill" /></template>
    </ConfirmModal>
  </div>
</template>

<style scoped>
.modal-overlay {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.6);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 1000;
  backdrop-filter: blur(16px);
  -webkit-backdrop-filter: blur(16px);
  animation: fadeIn 0.3s ease;
}

@keyframes fadeIn {
  from { opacity: 0; }
  to { opacity: 1; }
}

.modal-content {
  width: 90vw;
  max-width: 860px;
  height: 80vh;
  max-height: 640px;
  background: rgba(25, 25, 30, 0.85);
  backdrop-filter: blur(24px);
  -webkit-backdrop-filter: blur(24px);
  border: 1px solid rgba(255, 255, 255, 0.08);
  border-radius: 20px;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  box-shadow: 0 24px 48px rgba(0,0,0,0.5), inset 0 1px 0 rgba(255,255,255,0.05);
  transform: translateY(0);
  animation: modalSlideUp 0.4s cubic-bezier(0.16, 1, 0.3, 1);
  color: #fff;
  font-family: var(--font-sans);
}

@keyframes modalSlideUp {
  from { opacity: 0; transform: translateY(20px) scale(0.98); }
  to { opacity: 1; transform: translateY(0) scale(1); }
}

.modal-header {
  padding: 1.25rem 2rem;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: rgba(0, 0, 0, 0.2);
}

.modal-header h2 {
  margin: 0;
  font-size: 1.125rem;
  font-weight: 600;
  letter-spacing: -0.01em;
  text-shadow: 0 2px 10px rgba(0,0,0,0.5);
}

.close-btn {
  background: transparent;
  border: none;
  color: rgba(255, 255, 255, 0.5);
  cursor: pointer;
  padding: 0.5rem;
  border-radius: 8px;
  transition: all 0.2s ease;
  display: flex;
  align-items: center;
  justify-content: center;
}
.close-btn:hover { 
  background: rgba(255, 255, 255, 0.1); 
  color: #fff; 
}

.modal-body {
  flex: 1;
  display: flex;
  min-height: 0;
}

/* 左侧栏 */
.soul-list-panel {
  width: 260px;
  border-right: 1px solid rgba(255, 255, 255, 0.08);
  display: flex;
  flex-direction: column;
  background: rgba(0, 0, 0, 0.15);
}

.new-soul-btn {
  margin: 1.25rem;
  padding: 0.75rem;
  background: transparent;
  border: 1px dashed rgba(255, 255, 255, 0.2);
  border-radius: 12px;
  color: rgba(255, 255, 255, 0.7);
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 0.5rem;
  cursor: pointer;
  font-size: 0.875rem;
  font-weight: 500;
  transition: all 0.3s cubic-bezier(0.16, 1, 0.3, 1);
}
.new-soul-btn:hover { 
  border-color: rgba(220, 245, 117, 0.5); 
  color: var(--accent); 
  background: rgba(220, 245, 117, 0.05);
}
.new-soul-btn.active {
  background: rgba(220, 245, 117, 0.1);
  border: 1px solid var(--accent);
  color: var(--accent);
}

.list-container {
  flex: 1;
  overflow-y: auto;
  padding: 0 1rem 1rem;
}

.list-container::-webkit-scrollbar {
  width: 4px;
}
.list-container::-webkit-scrollbar-thumb {
  background: rgba(255, 255, 255, 0.1);
  border-radius: 4px;
}

.loading-msg, .empty-msg {
  font-size: 0.875rem;
  color: rgba(255, 255, 255, 0.4);
  text-align: center;
  padding: 2rem 0;
}

.soul-list-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0.75rem 1rem;
  border-radius: 12px;
  cursor: pointer;
  margin-bottom: 0.375rem;
  color: rgba(255, 255, 255, 0.6);
  border: 1px solid transparent;
  transition: all 0.3s cubic-bezier(0.16, 1, 0.3, 1);
  position: relative;
  overflow: hidden;
}

.soul-list-item:hover { 
  background: rgba(255, 255, 255, 0.05); 
  color: #fff; 
  transform: translateY(-1px);
}

.soul-list-item.active { 
  background: rgba(220, 245, 117, 0.08); 
  color: #fff; 
  border-color: rgba(220, 245, 117, 0.2);
}

.soul-list-item.active::before {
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

.soul-name {
  font-size: 0.875rem;
  font-weight: 500;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  flex: 1;
}

.delete-icon-btn {
  display: none;
  background: none;
  border: none;
  color: rgba(255, 255, 255, 0.3);
  cursor: pointer;
  padding: 6px;
  border-radius: 6px;
  transition: all 0.2s;
}
.soul-list-item:hover .delete-icon-btn { display: flex; align-items: center; justify-content: center; }
.delete-icon-btn:hover { color: #f87171; background: rgba(248, 113, 113, 0.15); }

/* 右侧编辑区 */
.soul-edit-panel {
  flex: 1;
  padding: 2rem;
  display: flex;
  flex-direction: column;
  gap: 1.25rem;
  background: transparent;
}

.form-group {
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
}
.form-group.flex-1 { flex: 1; }

.form-group label {
  font-size: 0.875rem;
  color: rgba(255, 255, 255, 0.6);
  font-weight: 500;
}

.form-group input, .form-group textarea {
  background: rgba(0, 0, 0, 0.3);
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: 12px;
  padding: 0.875rem 1rem;
  color: #fff;
  font-family: inherit;
  font-size: 0.875rem;
  outline: none;
  transition: all 0.3s;
}

.form-group textarea {
  flex: 1;
  resize: none;
  line-height: 1.6;
  font-family: var(--font-mono), monospace; /* 使用等宽字体提升专业感 */
}

.form-group input::placeholder, .form-group textarea::placeholder {
  color: rgba(255, 255, 255, 0.2);
}

.form-group input:focus, .form-group textarea:focus { 
  border-color: rgba(220, 245, 117, 0.5); 
  background: rgba(0, 0, 0, 0.5);
  box-shadow: 0 0 0 2px rgba(220, 245, 117, 0.1);
}

.form-actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 1rem;
}

.save-btn {
  display: flex;
  align-items: center;
  gap: 8px;
  background: var(--accent);
  color: var(--accent-fg);
  border: none;
  padding: 0.75rem 1.5rem;
  border-radius: 12px;
  font-weight: 600;
  font-size: 0.875rem;
  cursor: pointer;
  transition: all 0.3s cubic-bezier(0.16, 1, 0.3, 1);
}

.save-btn:hover:not(:disabled) {
  transform: translateY(-2px);
  background: #e6ff7a;
}
.save-btn:active:not(:disabled) {
  transform: translateY(0);
}
.save-btn:disabled { 
  opacity: 0.4; 
  cursor: not-allowed; 
  box-shadow: none;
  transform: none;
}
</style>

