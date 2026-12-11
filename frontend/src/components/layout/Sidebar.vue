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
 *
 * 动效语言(react-bits 风格):
 *   - 品牌字标 ShinyText 流光
 *   - 会话列表加载时逐条 blur-fade 交错入场
 *   - 会话项 hover 时 accent 聚光灯跟随光标(SpotlightCard 效果)
 */
import { ref, computed, onMounted, nextTick } from 'vue';
import { useRouter } from 'vue-router';
import { listSessions } from '@/api/sessions';
import SoulManagerModal from './SoulManagerModal.vue';
import GithubManagerModal from './GithubManagerModal.vue';
import EmailConnectionModal from './EmailConnectionModal.vue';
import ConfirmModal from '@/components/ui/ConfirmModal.vue';
import ShinyText from '@/components/ui/ShinyText.vue';
import { PhEnvelopeSimple, PhSignOut, PhTrash } from '@phosphor-icons/vue';

const router = useRouter();

const props = defineProps({
  activeId: { type: String, default: null },
  username: { type: String, default: '' }
});
const emit = defineEmits(['new-chat', 'select-chat', 'delete-chat', 'logout']);

const sessions = ref([]);
const isLoading = ref(false);
const loadError = ref(null);
const listLoaded = ref(false); // 控制列表交错入场动画

const showSoulModal = ref(false);
const showGithubModal = ref(false);
const showEmailModal = ref(false);
const showLogoutModal = ref(false);
const pendingDeleteId = ref(null); // 待确认删除的会话 id

async function fetchSessions() {
  isLoading.value = true;
  loadError.value = null;
  listLoaded.value = false;
  try {
    sessions.value = await listSessions();
    // 等 DOM 更新后再触发交错入场
    await nextTick();
    requestAnimationFrame(() => {
      listLoaded.value = true;
    });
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

/** SpotlightCard 效果:把光标位置写到元素 CSS 变量上 */
function onItemMouseMove(e) {
  const el = e.currentTarget;
  const rect = el.getBoundingClientRect();
  el.style.setProperty('--mx', `${e.clientX - rect.left}px`);
  el.style.setProperty('--my', `${e.clientY - rect.top}px`);
}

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
  pendingDeleteId.value = id;
}

function confirmDelete() {
  emit('delete-chat', pendingDeleteId.value);
  pendingDeleteId.value = null;
}

// 待删除会话的标题（确认弹窗里展示）
const pendingDeleteTitle = computed(() => {
  const s = sessions.value.find(x => x.id === pendingDeleteId.value);
  return s?.title || '新会话';
});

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
        <svg class="brand-mark" viewBox="0 0 24 24" width="16" height="16" fill="none" xmlns="http://www.w3.org/2000/svg">
          <path d="M12 2L14.8 9.2L22 12L14.8 14.8L12 22L9.2 14.8L2 12L9.2 9.2L12 2Z" fill="var(--accent)" />
        </svg>
        <ShinyText text="atelier" :speed="5" class-name="brand-name" />
      </div>

      <button class="new-chat-btn" @click="onNewChat">
        <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <line x1="12" y1="5" x2="12" y2="19"></line>
          <line x1="5" y1="12" x2="19" y2="12"></line>
        </svg>
        新建对话
      </button>
    </div>

    <div class="sidebar-content">
      <div class="section-title">
        最近对话
        <span v-if="sessions.length > 0" class="section-count">{{ sessions.length }}</span>
      </div>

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
          v-for="(s, i) in sessions"
          :key="s.id"
          class="chat-item"
          :class="{ active: s.id === activeId, loaded: listLoaded }"
          :style="listLoaded ? undefined : { transitionDelay: `${Math.min(i, 12) * 35}ms` }"
          @click="onSelect(s.id)"
          @mousemove="onItemMouseMove"
        >
          <span class="chat-title" :title="s.title">{{ s.title || '新会话' }}</span>
          <div class="chat-item-right">
            <span class="chat-time">{{ formatTime(s.updateTime) }}</span>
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
      <!-- 工具入口:克制的图标行,hover 出提示 -->
      <div class="footer-tools">
        <button class="tool-btn" title="知识库管理" aria-label="知识库管理" @click="router.push('/knowledge')">
          <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z"></path>
          </svg>
        </button>
        <button class="tool-btn" title="性格管理" aria-label="性格管理" @click="showSoulModal = true">
          <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"></path>
            <circle cx="12" cy="7" r="4"></circle>
          </svg>
        </button>
        <button class="tool-btn" title="连接邮箱" aria-label="连接邮箱" @click="showEmailModal = true">
          <PhEnvelopeSimple :size="18" />
        </button>
        <button class="tool-btn" title="GitHub 接入" aria-label="GitHub 接入" @click="showGithubModal = true">
          <svg width="15" height="15" viewBox="0 0 24 24" fill="currentColor" xmlns="http://www.w3.org/2000/svg">
            <path d="M12 .5C5.65.5.5 5.65.5 12c0 5.08 3.29 9.39 7.86 10.91.58.11.79-.25.79-.56 0-.28-.01-1.02-.02-2-3.2.7-3.88-1.54-3.88-1.54-.52-1.33-1.27-1.68-1.27-1.68-1.04-.71.08-.7.08-.7 1.15.08 1.76 1.18 1.76 1.18 1.02 1.75 2.68 1.25 3.34.95.1-.74.4-1.25.73-1.54-2.55-.29-5.23-1.28-5.23-5.67 0-1.25.45-2.27 1.18-3.07-.12-.29-.51-1.46.11-3.04 0 0 .96-.31 3.15 1.17a10.9 10.9 0 0 1 5.74 0c2.19-1.48 3.15-1.17 3.15-1.17.62 1.58.23 2.75.11 3.04.73.8 1.18 1.82 1.18 3.07 0 4.4-2.69 5.38-5.25 5.66.41.36.78 1.05.78 2.12 0 1.53-.01 2.77-.01 3.15 0 .31.21.68.8.56A11.51 11.51 0 0 0 23.5 12C23.5 5.65 18.35.5 12 .5z"/>
          </svg>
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
    <EmailConnectionModal v-if="showEmailModal" @close="showEmailModal = false" />
    <ConfirmModal
      v-if="showLogoutModal"
      title="确认退出登录"
      description="您确定要退出当前账号吗？需要重新登录才能继续使用对话功能。"
      confirm-text="确认退出"
      @close="showLogoutModal = false"
      @confirm="confirmLogout"
    >
      <template #icon><PhSignOut :size="24" weight="fill" /></template>
    </ConfirmModal>
    <ConfirmModal
      v-if="pendingDeleteId"
      title="删除会话"
      :description="`确定删除「${pendingDeleteTitle}」吗？会话中的消息将一并清除，此操作无法撤销。`"
      confirm-text="确认删除"
      @close="pendingDeleteId = null"
      @confirm="confirmDelete"
    >
      <template #icon><PhTrash :size="24" weight="fill" /></template>
    </ConfirmModal>
  </aside>
</template>

<style scoped>
.sidebar {
  width: 248px;
  background-color: var(--bg-sidebar);
  border-right: 1px solid var(--border);
  display: flex;
  flex-direction: column;
  height: 100%;
  flex-shrink: 0;
  transition: width 0.3s var(--ease-out), opacity 0.3s ease;
  overflow: hidden;
  white-space: nowrap; /* 折叠动画过程中内容不换行 */
}

.sidebar.collapsed {
  width: 0;
  border-right: none;
  opacity: 0;
}

/* ---------- 头部 ---------- */
.sidebar-header {
  padding: 1.125rem 0.875rem 0.75rem;
}

.brand {
  display: flex;
  align-items: center;
  gap: 0.4375rem;
  padding: 0 0.25rem;
  margin-bottom: 1rem;
}

.brand-mark {
  transition: transform 0.6s var(--ease-out);
}
.brand:hover .brand-mark {
  transform: rotate(180deg);
}

.brand-name {
  font-size: 0.9375rem;
  font-weight: 650;
  letter-spacing: -0.02em;
}

/* 新建对话:细描边幽灵按钮 + hover 流光扫过 */
.new-chat-btn {
  position: relative;
  overflow: hidden;
  width: 100%;
  background: transparent;
  color: var(--fg-muted);
  border: 1px solid var(--border-strong);
  border-radius: 8px;
  padding: 0.5rem 0.75rem;
  font-size: 0.8125rem;
  font-weight: 500;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 0.4375rem;
  cursor: pointer;
  transition: color var(--t-fast), border-color var(--t-fast), background var(--t-fast);
}
.new-chat-btn::before {
  content: '';
  position: absolute;
  top: 0;
  left: -80%;
  width: 55%;
  height: 100%;
  background: linear-gradient(105deg, transparent, rgba(220, 245, 117, 0.1), transparent);
  transform: skewX(-20deg);
  transition: left 0.6s var(--ease-out);
  pointer-events: none;
}
.new-chat-btn:hover {
  color: var(--fg);
  border-color: rgba(220, 245, 117, 0.35);
  background: var(--accent-soft);
}
.new-chat-btn:hover::before {
  left: 125%;
}
.new-chat-btn:active {
  transform: translateY(0.5px);
}

/* ---------- 会话列表 ---------- */
.sidebar-content {
  flex: 1;
  overflow-y: auto;
  padding: 0.25rem 0 1rem;
  scrollbar-width: thin;
  scrollbar-color: rgba(255, 255, 255, 0.08) transparent;
}

.sidebar-content::-webkit-scrollbar {
  width: 4px;
}
.sidebar-content::-webkit-scrollbar-track {
  background: transparent;
}
.sidebar-content::-webkit-scrollbar-thumb {
  background: rgba(255, 255, 255, 0.08);
  border-radius: 4px;
}
.sidebar-content::-webkit-scrollbar-thumb:hover {
  background: rgba(255, 255, 255, 0.16);
}

.section-title {
  display: flex;
  align-items: center;
  gap: 0.375rem;
  font-size: 0.625rem;
  font-weight: 600;
  letter-spacing: 0.1em;
  text-transform: uppercase;
  color: var(--fg-subtle);
  padding: 0.5rem 1.125rem 0.5rem;
}

.section-count {
  font-family: var(--font-mono);
  font-size: 0.5625rem;
  letter-spacing: 0;
  color: var(--fg-subtle);
  background: rgba(255, 255, 255, 0.05);
  border: 1px solid rgba(255, 255, 255, 0.05);
  border-radius: 999px;
  padding: 0.0625rem 0.375rem;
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
  gap: 0.5rem;
  padding: 0.5rem 0.625rem;
  border-radius: 7px;
  cursor: pointer;
  color: var(--fg-muted);
  position: relative;
  -webkit-font-smoothing: antialiased;
  /* 初始态:blur-fade 入场前 */
  opacity: 0;
  transform: translateY(8px);
  filter: blur(4px);
  transition:
    opacity 0.45s ease,
    transform 0.45s var(--ease-out),
    filter 0.45s ease,
    background var(--t-fast),
    color var(--t-fast);
}
.chat-item.loaded {
  opacity: 1;
  transform: translateY(0);
  filter: blur(0);
}
.chat-item:hover {
  background: rgba(255, 255, 255, 0.045);
  color: var(--fg);
}
.chat-item.active {
  background: rgba(255, 255, 255, 0.07);
  color: var(--fg);
}

/* SpotlightCard:hover 时 accent 聚光灯跟随光标 */
.chat-item::after {
  content: '';
  position: absolute;
  inset: 0;
  border-radius: inherit;
  background: radial-gradient(
    130px circle at var(--mx, 50%) var(--my, 50%),
    rgba(220, 245, 117, 0.08),
    transparent 65%
  );
  opacity: 0;
  transition: opacity var(--t-base);
  pointer-events: none;
}
.chat-item:hover::after {
  opacity: 1;
}

/* active 项左侧 accent 竖条 */
.chat-item.active::before {
  content: '';
  position: absolute;
  left: -0.5rem;
  top: 50%;
  transform: translateY(-50%);
  width: 2px;
  height: 50%;
  border-radius: 0 2px 2px 0;
  background: var(--accent);
}

.chat-title {
  font-size: 0.8125rem;
  font-weight: 450;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  flex: 1;
  min-width: 0;
}
.chat-item.active .chat-title {
  font-weight: 550;
}

.chat-item-right {
  display: flex;
  align-items: center;
  gap: 0.25rem;
  flex-shrink: 0;
}

.chat-time {
  font-size: 10px;
  color: var(--fg-subtle);
  transition: color var(--t-fast);
}

/* 始终占位,hover 时淡入 —— 避免 display 切换造成时间文字布局跳动 */
.delete-btn {
  background: transparent;
  border: none;
  color: var(--fg-subtle);
  cursor: pointer;
  padding: 2px;
  border-radius: 4px;
  display: inline-flex;
  opacity: 0;
  visibility: hidden;
  transition: opacity var(--t-fast), visibility var(--t-fast), color var(--t-fast), background var(--t-fast);
}
.chat-item:hover .delete-btn,
.delete-btn:focus-visible {
  opacity: 1;
  visibility: visible;
}
.delete-btn:hover { color: #f87171; background: rgba(248, 113, 113, 0.1); }

/* ---------- 底部 ---------- */
.sidebar-footer {
  padding: 0.625rem 0.875rem 0.875rem;
  border-top: 1px solid var(--border);
}

/* 工具入口:一行安静的图标按钮 */
.footer-tools {
  display: flex;
  gap: 0.25rem;
  margin-bottom: 0.625rem;
}

.tool-btn {
  flex: 1;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0.4375rem 0;
  background: transparent;
  border: 1px solid transparent;
  border-radius: 7px;
  color: var(--fg-subtle);
  cursor: pointer;
  transition: color var(--t-fast), background var(--t-fast), transform var(--t-fast);
}
.tool-btn:hover {
  color: var(--fg);
  background: rgba(255, 255, 255, 0.05);
  transform: translateY(-1px);
}
.tool-btn:active {
  transform: translateY(0);
}

.user-profile {
  display: flex;
  align-items: center;
  gap: 0.625rem;
  padding: 0.25rem 0.25rem 0;
}

.avatar {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.08);
  border: 1px solid rgba(255, 255, 255, 0.06);
  color: var(--fg);
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 600;
  font-size: 12px;
  flex-shrink: 0;
  transition: border-color var(--t-base), box-shadow var(--t-base);
}
.user-profile:hover .avatar {
  border-color: rgba(220, 245, 117, 0.4);
  box-shadow: 0 0 0 3px rgba(220, 245, 117, 0.08);
}

.username {
  font-size: 0.8125rem;
  color: var(--fg-muted);
  font-weight: 500;
  flex: 1;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.logout-btn {
  background: transparent;
  border: none;
  color: var(--fg-subtle);
  cursor: pointer;
  padding: 0.3rem;
  border-radius: 6px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  transition: color var(--t-fast), background var(--t-fast);
}

.logout-btn:hover {
  color: #f87171;
  background: rgba(248, 113, 113, 0.08);
}

.logout-btn svg {
  width: 14px;
  height: 14px;
}
</style>
