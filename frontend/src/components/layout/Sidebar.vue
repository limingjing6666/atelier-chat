<script setup>
/**
 * Sidebar. Left-side session list + user area.
 *
 * 数据流：
 *   mounted → fetchSessions → listSessions() API → 渲染
 *   用户点"新对话" → emit('new-chat') → ChatView 调 newSession() → fetchSessions 刷新
 *   用户点某条 → emit('select-chat', id) → ChatView 调 switchSession()
 *   hover → 显示删除按钮 → emit('delete-chat', id) → ChatView 调 deleteCurrent() → fetchSessions 刷新
 *   底部用户区:显示当前用户名 + 登出按钮(emit('logout'))
 *
 * active session 由 ChatView 通过 :active-id 传入，匹配上的项加 active 样式。
 */
import { ref, computed, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import { listSessions } from '@/api/sessions';
import SoulManagerModal from './SoulManagerModal.vue';
import GithubManagerModal from './GithubManagerModal.vue';
import LogoutConfirmModal from './LogoutConfirmModal.vue';

const router = useRouter();

const props = defineProps({
  activeId: { type: String, default: null },
  username: { type: String, default: '' }
});
const emit = defineEmits(['new-chat', 'select-chat', 'delete-chat', 'logout']);

const sessions = ref([]);
const isLoading = ref(false);
const loadError = ref(null);

const showSoulModal = ref(false);
const showGithubModal = ref(false);
const showLogoutModal = ref(false);

async function fetchSessions() {
  isLoading.value = true;
  loadError.value = null;
  try {
    sessions.value = await listSessions();
  } catch (err) {
    loadError.value = err.message;
    sessions.value = [];
  } finally {
    isLoading.value = false;
  }
}

onMounted(fetchSessions);

// 暴露给父组件手动刷新和获取当前列表
defineExpose({ refresh: fetchSessions, sessions });

/** 把 ISO 时间戳格式化成"刚刚 / X 分钟前 / X 小时前 / YYYY-MM-DD" */
function formatTime(iso) {
  if (!iso) return '';
  const d = new Date(iso);
  const now = Date.now();
  const diff = Math.floor((now - d.getTime()) / 1000);
  if (diff < 60) return '刚刚';
  if (diff < 3600) return `${Math.floor(diff / 60)} 分钟前`;
  if (diff < 86400) return `${Math.floor(diff / 3600)} 小时前`;
  if (diff < 86400 * 7) return `${Math.floor(diff / 86400)} 天前`;
  // 超过一周显示日期
  const yyyy = d.getFullYear();
  const mm = String(d.getMonth() + 1).padStart(2, '0');
  const dd = String(d.getDate()).padStart(2, '0');
  return `${yyyy}-${mm}-${dd}`;
}

function onNewChat() {
  emit('new-chat');
}

function onSelect(id) {
  emit('select-chat', id);
}

function onDelete(e, id) {
  // 阻止冒泡，避免触发 li 的 onSelect
  e.stopPropagation();
  if (confirm('删除这个会话？消息会一起清掉。')) {
    emit('delete-chat', id);
  }
}

function onLogout() {
  showLogoutModal.value = true;
}

function confirmLogout() {
  showLogoutModal.value = false;
  emit('logout');
}

// 用户名首字母(中文取最后那个字),作为头像显示
const avatarLetter = computed(() => {
  const name = (props.username || '').trim();
  if (!name) return '?';
  // 中文:取最后一个字;英文:取首字母大写
  const lastChar = name.charAt(name.length - 1);
  return lastChar.toUpperCase();
});
</script>

<template>
  <aside class="sidebar">
    <div class="sidebar-header">
      <div class="brand">
        <svg viewBox="0 0 24 24" width="20" height="20" fill="none" xmlns="http://www.w3.org/2000/svg">
          <path d="M12 2L14.8 9.2L22 12L14.8 14.8L12 22L9.2 14.8L2 12L9.2 9.2L12 2Z" fill="var(--accent)" />
        </svg>
        <span class="brand-name">atelier</span>
      </div>

      <button class="new-chat-btn" @click="onNewChat">
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <line x1="12" y1="5" x2="12" y2="19"></line>
          <line x1="5" y1="12" x2="19" y2="12"></line>
        </svg>
        新建对话
      </button>
    </div>

    <div class="sidebar-content">
      <div class="section-title">最近对话</div>

      <!-- 加载中 -->
      <div v-if="isLoading" class="state">加载中...</div>

      <!-- 加载失败 -->
      <div v-else-if="loadError" class="state error" @click="fetchSessions" role="button" tabindex="0">
        加载失败 · 点击重试
      </div>

      <!-- 空状态 -->
      <div v-else-if="sessions.length === 0" class="state">
        还没有会话<br />点上方"新建对话"开始
      </div>

      <!-- 会话列表 -->
      <ul v-else class="chat-list">
        <li
          v-for="s in sessions"
          :key="s.id"
          class="chat-item"
          :class="{ active: s.id === activeId }"
          @click="onSelect(s.id)"
        >
          <div class="chat-item-left">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"></path>
            </svg>
            <span class="chat-title" :title="s.title">{{ s.title || '新会话' }}</span>
          </div>
          <div class="chat-item-right">
            <span class="chat-time" :class="{ 'active-text': s.id === activeId }">
              {{ formatTime(s.updateTime) }}
            </span>
            <button
              class="delete-btn"
              aria-label="删除会话"
              @click="onDelete($event, s.id)"
            >
              <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <polyline points="3 6 5 6 21 6"></polyline>
                <path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"></path>
              </svg>
            </button>
          </div>
        </li>
      </ul>
    </div>

    <div class="sidebar-footer">
      <div class="sidebar-footer-actions">
        <button class="manage-souls-btn" @click="router.push('/knowledge')">
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z"></path>
          </svg>
          <span>知识库管理</span>
        </button>

        <button class="manage-souls-btn" @click="showSoulModal = true">
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"></path>
            <circle cx="12" cy="7" r="4"></circle>
          </svg>
          <span>Manage Souls</span>
        </button>

        <button class="manage-souls-btn" @click="showGithubModal = true">
          <svg width="14" height="14" viewBox="0 0 24 24" fill="currentColor" xmlns="http://www.w3.org/2000/svg">
            <path d="M12 .5C5.65.5.5 5.65.5 12c0 5.08 3.29 9.39 7.86 10.91.58.11.79-.25.79-.56 0-.28-.01-1.02-.02-2-3.2.7-3.88-1.54-3.88-1.54-.52-1.33-1.27-1.68-1.27-1.68-1.04-.71.08-.7.08-.7 1.15.08 1.76 1.18 1.76 1.18 1.02 1.75 2.68 1.25 3.34.95.1-.74.4-1.25.73-1.54-2.55-.29-5.23-1.28-5.23-5.67 0-1.25.45-2.27 1.18-3.07-.12-.29-.51-1.46.11-3.04 0 0 .96-.31 3.15 1.17a10.9 10.9 0 0 1 5.74 0c2.19-1.48 3.15-1.17 3.15-1.17.62 1.58.23 2.75.11 3.04.73.8 1.18 1.82 1.18 3.07 0 4.4-2.69 5.38-5.25 5.66.41.36.78 1.05.78 2.12 0 1.53-.01 2.77-.01 3.15 0 .31.21.68.8.56A11.51 11.51 0 0 0 23.5 12C23.5 5.65 18.35.5 12 .5z"/>
          </svg>
          <span>GitHub 接入</span>
        </button>
      </div>

      <div class="user-profile">
        <div class="avatar">{{ avatarLetter }}</div>
        <span class="username" :title="username">{{ username || '未登录' }}</span>
        <button
          v-if="username"
          class="logout-btn"
          @click="onLogout"
          title="退出登录"
          aria-label="退出登录"
        >
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"></path>
            <polyline points="16 17 21 12 16 7"></polyline>
            <line x1="21" y1="12" x2="9" y2="12"></line>
          </svg>
        </button>
      </div>
    </div>
    
    <SoulManagerModal v-if="showSoulModal" @close="showSoulModal = false" />
    <GithubManagerModal v-if="showGithubModal" @close="showGithubModal = false" />
    <LogoutConfirmModal v-if="showLogoutModal" @close="showLogoutModal = false" @confirm="confirmLogout" />
  </aside>
</template>

<style scoped>
.sidebar {
  width: 260px;
  background-color: #121212;
  border-right: 1px solid var(--border);
  display: flex;
  flex-direction: column;
  height: 100%;
  flex-shrink: 0;
  transition: width 0.3s cubic-bezier(0.25, 0.8, 0.25, 1), opacity 0.3s ease;
  overflow: hidden;
}

.sidebar.collapsed {
  width: 0;
  border-right: none;
  opacity: 0;
}

.sidebar-header {
  padding: 1.5rem 1rem 1rem;
}

.brand {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  font-weight: 600;
  font-size: 1.125rem;
  margin-bottom: 1.5rem;
  color: #fff;
}

.brand-name { 
  letter-spacing: -0.04em;
  background: linear-gradient(90deg, #fff, #a3a3a3);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
  font-weight: 700;
}

.new-chat-btn {
  width: 100%;
  background: var(--accent);
  color: #000;
  border: 1px solid var(--accent);
  border-radius: 12px;
  padding: 0.8rem 1rem;
  font-size: 0.95rem;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 0.5rem;
  cursor: pointer;
  transition: all 0.3s cubic-bezier(0.16, 1, 0.3, 1);
  box-shadow: 0 4px 16px rgba(220, 245, 117, 0.15);
}
.new-chat-btn:hover {
  background: #e6ff7a;
  box-shadow: 0 6px 20px rgba(220, 245, 117, 0.25);
  transform: translateY(-1px);
}
.new-chat-btn:active {
  transform: translateY(1px);
}

.sidebar-content {
  flex: 1;
  overflow-y: auto;
  padding: 1rem 0;
  scrollbar-width: thin;
  scrollbar-color: rgba(255, 255, 255, 0.1) transparent;
}

.sidebar-content::-webkit-scrollbar {
  width: 4px;
}

.sidebar-content::-webkit-scrollbar-track {
  background: transparent;
}

.sidebar-content::-webkit-scrollbar-thumb {
  background: rgba(255, 255, 255, 0.1);
  border-radius: 4px;
}

.sidebar-content::-webkit-scrollbar-thumb:hover {
  background: rgba(255, 255, 255, 0.2);
}

.section-title {
  font-size: var(--fs-xs);
  color: var(--fg-subtle);
  padding: 0 1rem 0.75rem;
  font-weight: 500;
}

.state {
  padding: 1.5rem 1rem;
  color: var(--fg-subtle);
  font-size: var(--fs-sm);
  text-align: center;
  line-height: 1.6;
}
.state.error {
  color: #f87171;
  cursor: pointer;
}
.state.error:hover { color: #fca5a5; }

.chat-list {
  list-style: none;
  margin: 0;
  padding: 0 0.5rem;
}

.chat-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0.75rem;
  border-radius: 10px;
  cursor: pointer;
  color: rgba(255, 255, 255, 0.75);
  transition: all 0.25s ease;
  margin-bottom: 0.25rem;
  gap: 0.5rem;
  border: 1px solid transparent;
  -webkit-font-smoothing: antialiased;
}
.chat-item:hover { 
  background: rgba(255, 255, 255, 0.04); 
  color: #ffffff; 
}
.chat-item.active { 
  background: rgba(220, 245, 117, 0.08);
  color: #ffffff;
  border-color: rgba(220, 245, 117, 0.2);
  box-shadow: inset 0 0 12px rgba(220, 245, 117, 0.05);
}

.chat-item-left {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  overflow: hidden;
  flex: 1;
  min-width: 0;
}

.chat-title {
  font-size: 0.85rem;
  font-weight: 500;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.chat-item.active .chat-title {
  font-weight: 600;
}

.chat-item-right {
  display: flex;
  align-items: center;
  gap: 0.25rem;
  flex-shrink: 0;
}

.chat-time {
  font-size: 10px;
  color: rgba(255, 255, 255, 0.35);
}
.chat-time.active-text { color: var(--accent); font-weight: 600; }

.delete-btn {
  display: none;
  background: transparent;
  border: none;
  color: var(--fg-subtle);
  cursor: pointer;
  padding: 2px;
  border-radius: 3px;
  transition: color var(--t-fast), background var(--t-fast);
}
.chat-item:hover .delete-btn { display: inline-flex; }
.delete-btn:hover { color: #f87171; background: rgba(248, 113, 113, 0.1); }

.sidebar-footer {
  padding: 1.25rem 1rem;
  border-top: 1px solid rgba(255, 255, 255, 0.05);
  background: linear-gradient(180deg, transparent, rgba(0,0,0,0.2));
}

.sidebar-footer-actions {
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
  margin-bottom: 1.25rem;
}

.manage-souls-btn {
  width: 100%;
  background: rgba(255, 255, 255, 0.02);
  border: 1px solid rgba(255, 255, 255, 0.05);
  color: rgba(255, 255, 255, 0.7);
  padding: 0.75rem;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 0.5rem;
  font-size: 0.85rem;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.25s cubic-bezier(0.16, 1, 0.3, 1);
}
.manage-souls-btn:hover {
  background: rgba(255, 255, 255, 0.08);
  color: #fff;
  border-color: rgba(255, 255, 255, 0.15);
  transform: translateY(-1px);
}
.manage-souls-btn:active {
  transform: translateY(1px);
}

.user-profile {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  padding: 0.75rem;
  background: rgba(0, 0, 0, 0.25);
  border: 1px solid rgba(255, 255, 255, 0.08);
  border-radius: 14px;
  box-shadow: inset 0 2px 8px rgba(0, 0, 0, 0.2);
}

.avatar {
  width: 32px;
  height: 32px;
  border-radius: 10px;
  background: linear-gradient(135deg, var(--accent), #b4d330);
  color: #000;
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 700;
  font-size: 14px;
  flex-shrink: 0;
  box-shadow: 0 2px 8px rgba(220, 245, 117, 0.3);
}

.username {
  font-size: 0.9rem;
  color: #fff;
  font-weight: 500;
  flex: 1;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.logout-btn {
  background: rgba(255, 255, 255, 0.05);
  border: 1px solid rgba(255, 255, 255, 0.1);
  color: rgba(255, 255, 255, 0.6);
  cursor: pointer;
  padding: 0.4rem;
  border-radius: 8px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  transition: all 0.25s;
}

.logout-btn:hover {
  color: #f87171;
  background: rgba(248, 113, 113, 0.1);
  border-color: rgba(248, 113, 113, 0.2);
}

.logout-btn svg {
  width: 14px;
  height: 14px;
}
</style>