<script setup>
import { ref, onMounted } from 'vue';
import { listSouls, createSoul, updateSoul, deleteSoul } from '@/api/souls';
import { PhX, PhPlus, PhTrash, PhFloppyDisk } from '@phosphor-icons/vue';

const emit = defineEmits(['close']);

const souls = ref([]);
const isLoading = ref(false);

const activeSoulId = ref(null);
const editForm = ref({ name: '', content: '' });
const isSaving = ref(false);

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
    alert('Name and content are required');
    return;
  }
  isSaving.value = true;
  try {
    if (activeSoulId.value === 'new') {
      await createSoul(editForm.value.name, editForm.value.content);
    } else {
      await updateSoul(activeSoulId.value, editForm.value.name, editForm.value.content);
    }
    await loadSouls();
    // 默认回到新增状态
    startNewSoul();
  } catch (e) {
    alert('Save failed: ' + e.message);
  } finally {
    isSaving.value = false;
  }
}

async function removeSoul(id) {
  if (!confirm('Are you sure you want to delete this soul?')) return;
  try {
    await deleteSoul(id);
    if (activeSoulId.value === id) {
      startNewSoul();
    }
    await loadSouls();
  } catch (e) {
    alert('Delete failed: ' + e.message);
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
  </div>
</template>

<style scoped>
.modal-overlay {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.5);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 1000;
  backdrop-filter: blur(2px);
}

.modal-content {
  width: 90vw;
  max-width: 800px;
  height: 80vh;
  max-height: 600px;
  background: var(--bg);
  border: 1px solid var(--border);
  border-radius: var(--r-lg);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  box-shadow: 0 10px 40px rgba(0, 0, 0, 0.3);
}

.modal-header {
  padding: 1rem 1.5rem;
  border-bottom: 1px solid var(--border);
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.modal-header h2 {
  margin: 0;
  font-size: var(--fs-lg);
  font-weight: 500;
}

.close-btn {
  background: transparent;
  border: none;
  color: var(--fg-subtle);
  cursor: pointer;
  padding: 0.25rem;
  border-radius: var(--r-sm);
}
.close-btn:hover { background: var(--bg-elevated); color: var(--fg); }

.modal-body {
  flex: 1;
  display: flex;
  min-height: 0;
}

.soul-list-panel {
  width: 240px;
  border-right: 1px solid var(--border);
  display: flex;
  flex-direction: column;
  background: var(--bg-elevated);
}

.new-soul-btn {
  margin: 1rem;
  padding: 0.75rem;
  background: transparent;
  border: 1px dashed var(--border-strong);
  border-radius: var(--r-md);
  color: var(--fg-muted);
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 0.5rem;
  cursor: pointer;
  font-size: var(--fs-sm);
  transition: all var(--t-fast);
}
.new-soul-btn:hover { border-color: var(--accent); color: var(--accent); }
.new-soul-btn.active { background: rgba(var(--accent-rgb), 0.1); border-style: solid; border-color: var(--accent); color: var(--accent); }

.list-container {
  flex: 1;
  overflow-y: auto;
  padding: 0 1rem 1rem;
}

.loading-msg, .empty-msg {
  font-size: var(--fs-sm);
  color: var(--fg-subtle);
  text-align: center;
  padding: 1rem 0;
}

.soul-list-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0.625rem 0.75rem;
  border-radius: var(--r-sm);
  cursor: pointer;
  margin-bottom: 0.25rem;
  color: var(--fg-muted);
}
.soul-list-item:hover { background: rgba(255,255,255,0.05); color: var(--fg); }
.soul-list-item.active { background: var(--bg); color: var(--fg); border-left: 3px solid var(--accent); }

.soul-name {
  font-size: var(--fs-sm);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.delete-icon-btn {
  display: none;
  background: none;
  border: none;
  color: var(--fg-subtle);
  cursor: pointer;
  padding: 2px;
  border-radius: 3px;
}
.soul-list-item:hover .delete-icon-btn { display: block; }
.delete-icon-btn:hover { color: #f87171; background: rgba(248, 113, 113, 0.1); }

.soul-edit-panel {
  flex: 1;
  padding: 1.5rem;
  display: flex;
  flex-direction: column;
  gap: 1rem;
  background: var(--bg);
}

.form-group {
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
}
.form-group.flex-1 { flex: 1; }

.form-group label {
  font-size: var(--fs-sm);
  color: var(--fg-muted);
  font-weight: 500;
}

.form-group input, .form-group textarea {
  background: var(--bg-elevated);
  border: 1px solid var(--border);
  border-radius: var(--r-md);
  padding: 0.75rem;
  color: var(--fg);
  font-family: inherit;
  font-size: var(--fs-sm);
  outline: none;
  transition: border-color var(--t-fast);
}
.form-group input:focus, .form-group textarea:focus { border-color: var(--accent); }

.form-group textarea {
  flex: 1;
  resize: none;
  line-height: 1.5;
}

.form-actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 0.5rem;
}

.save-btn {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  background: var(--accent);
  color: var(--accent-fg);
  border: none;
  padding: 0.625rem 1.25rem;
  border-radius: var(--r-md);
  font-weight: 500;
  cursor: pointer;
}
.save-btn:hover:not(:disabled) { opacity: 0.9; }
.save-btn:disabled { opacity: 0.5; cursor: not-allowed; }
</style>
