<script setup>
/**
 * ChatView. The single chat page. Composes layout chrome + chat components
 * and owns the chat stream lifecycle via useChatStream().
 */
import { computed, ref, watch, onMounted, onUnmounted } from 'vue';
import { useRouter } from 'vue-router';
import Sidebar from '@/components/layout/Sidebar.vue';
import BrandHeader from '@/components/layout/BrandHeader.vue';
import MessageList from '@/components/chat/MessageList.vue';
import ChatInput from '@/components/chat/ChatInput.vue';
import DocxPreview from '@/components/chat/DocxPreview.vue';
import HtmlPreview from '@/components/chat/HtmlPreview.vue';
import { storeToRefs } from 'pinia';
import { useChatStore } from '@/stores/chat';
import { useAuthStore } from '@/stores/auth';
import { usePreview } from '@/composables/usePreview';
import { listSouls } from '@/api/souls';

const chatStore = useChatStore();
const authStore = useAuthStore();

const {
  messages,
  isStreaming,
  error,
  sessionId
} = storeToRefs(chatStore);

const {
  send,
  switchSession,
  newSession,
  deleteCurrent,
  cancel
} = chatStore;

// 当前用户(Sidebar 底部显示用户名 + 头像用)
const { user } = storeToRefs(authStore);
const { logout } = authStore;
const router = useRouter();

const canSend = computed(() => !isStreaming.value);

// 错误提示 5 秒后自动消失,不再一直挂在底部
let errorTimer = null;
watch(error, (val) => {
  if (errorTimer) {
    clearTimeout(errorTimer);
    errorTimer = null;
  }
  if (val) {
    errorTimer = setTimeout(() => {
      error.value = null;
      errorTimer = null;
    }, 5000);
  }
});

// Ref to ChatInput so prompt starters can fill it
const inputRef = ref(null);

// Ref to Sidebar so we can refresh its list after operations.
// 注意：activeSoulName 计算属性会读 sidebarRef，必须先声明再使用。
const sidebarRef = ref(null);

// Fetch souls so we can map soulId to soul name
const soulsList = ref([]);
onMounted(async () => {
  try {
    soulsList.value = await listSouls();
  } catch (e) {
    console.warn('Failed to fetch souls for header mapping', e);
  }
});

const activeSoulName = computed(() => {
  if (!sessionId.value) return null; // No session active
  if (!sidebarRef.value) return null;
  // find the current session object from the sidebar's session list
  const currentSession = sidebarRef.value.sessions?.find(s => s.id === sessionId.value);
  if (!currentSession || !currentSession.soulId) return null;
  
  // map soulId to soulName
  const soul = soulsList.value.find(s => s.id === currentSession.soulId);
  return soul ? soul.name : '未知性格';
});

// 给 BrandHeader 显示当前 session 短 ID
const sessionShort = computed(() => {
  if (!sessionId.value) return '';
  // "limingjing-aB3f9c2d" -> "A3F9C2D" 之类，截后半段当短 ID
  const dash = sessionId.value.lastIndexOf('-');
  return dash >= 0 ? sessionId.value.slice(dash + 1).toUpperCase() : sessionId.value.toUpperCase();
});

// ==========================================
// Event handlers wired to child components
// ==========================================

async function onSend(payload) {
  await send(payload);
  // 流结束后刷新侧栏（会话的 updateTime/messageCount/preview/title 都变了）
  sidebarRef.value?.refresh();
}

function onCancel() {
  cancel();
}

// "新建对话"按钮
async function onNewChat() {
  await newSession();
  // 新会话也在侧栏里出现
  sidebarRef.value?.refresh();
}

// 点击侧栏某条
async function onSelectChat(id) {
  await switchSession(id);
  // 切完聚焦输入框，方便接着打字
  inputRef.value?.focus();
}

// 删除当前激活的会话（侧栏 hover 出来的删除按钮）
async function onDeleteChat(id) {
  // 只在删的是当前激活会话时才清空聊天区
  if (id === sessionId.value) {
    await deleteCurrent();
  } else {
    // 删别人的话，简单调 API，不动当前激活
    const { deleteSession } = await import('@/api/sessions');
    try {
      await deleteSession(id);
    } catch (e) {
      console.error('Delete failed:', e);
    }
  }
  sidebarRef.value?.refresh();
}

// 进入页面时让侧栏先拉一次（它也会自己 mounted 拉，这里只是兜底）
onMounted(() => {
  // 输入框自动 focus
  inputRef.value?.focus();
});

// 登出:清掉本地 token + 路由跳 /login
function onLogout() {
  logout();                  // useAuth 内部清状态 + tokenStore
  router.push('/login');
}

// ==========================================
// 预览侧边栏逻辑 (Word & HTML) — 状态由 usePreview 管理
// ==========================================
const {
  isPreviewOpen,
  previewType,
  previewUrl,
  previewHtmlContent,
  handlePreview,
  closePreview
} = usePreview();

const isSidebarCollapsed = ref(false);

// Esc 关闭预览面板
function onGlobalKeydown(e) {
  if (e.key === 'Escape' && isPreviewOpen.value) {
    closePreview();
  }
}
onMounted(() => window.addEventListener('keydown', onGlobalKeydown));
onUnmounted(() => window.removeEventListener('keydown', onGlobalKeydown));
</script>

<template>
  <div class="page-layout">
    <Sidebar
      ref="sidebarRef"
      :class="{ collapsed: isSidebarCollapsed }"
      :active-id="sessionId"
      :username="user?.userName || ''"
      @new-chat="onNewChat"
      @select-chat="onSelectChat"
      @delete-chat="onDeleteChat"
      @logout="onLogout"
    />

    <main class="main-content">
      <BrandHeader
        :session-short="sessionShort"
        :is-streaming="isStreaming"
        :idle="messages.length === 0 && !isStreaming"
        :soul-name="activeSoulName"
        :is-sidebar-collapsed="isSidebarCollapsed"
        @toggle-sidebar="isSidebarCollapsed = !isSidebarCollapsed"
      />

      <MessageList 
        :messages="messages" 
        @pick-prompt="(t) => inputRef?.setText(t)" 
        @preview="handlePreview"
      />

      <ChatInput
        ref="inputRef"
        :session-id="sessionId"
        :is-streaming="isStreaming"
        :can-send="canSend"
        @send="onSend"
        @cancel="onCancel"
      />

      <div v-if="error" class="error-toast" role="status">{{ error }}</div>
    </main>

    <!-- 右侧文档/代码预览侧边栏 -->
    <aside :class="['preview-sidebar', { 'is-open': isPreviewOpen }]">
      <div class="preview-header">
        <div class="preview-header-left">
          <!-- Word 图标 -->
          <svg v-if="previewType === 'word'" class="preview-type-icon word" xmlns="http://www.w3.org/2000/svg" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
            <polyline points="14 2 14 8 20 8"></polyline>
            <line x1="16" y1="13" x2="8" y2="13"></line>
            <line x1="16" y1="17" x2="8" y2="17"></line>
          </svg>
          <!-- HTML 图标 -->
          <svg v-else class="preview-type-icon html" xmlns="http://www.w3.org/2000/svg" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <polyline points="16 18 22 12 16 6"></polyline>
            <polyline points="8 6 2 12 8 18"></polyline>
          </svg>
          <h3 class="preview-title">{{ previewType === 'html' ? 'Artifact 预览' : '文档预览' }}</h3>
        </div>
        <button class="close-btn" @click="closePreview" title="关闭预览" aria-label="关闭预览">
          <svg xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <line x1="18" y1="6" x2="6" y2="18"></line>
            <line x1="6" y1="6" x2="18" y2="18"></line>
          </svg>
        </button>
      </div>
      
      <!-- Word 预览容器 -->
      <div class="preview-content" v-if="previewType === 'word' && previewUrl">
        <DocxPreview :url="previewUrl" />
      </div>

      <!-- HTML 网页预览容器 -->
      <div class="preview-content html-preview-wrapper" v-else-if="previewType === 'html' && previewHtmlContent">
        <HtmlPreview :code="previewHtmlContent" />
      </div>
    </aside>
  </div>
</template>

<style scoped>
.page-layout {
  display: flex;
  height: 100dvh;
  width: 100vw;
  overflow: hidden;
  background-color: var(--bg);
  position: relative; /* 窄屏时预览面板 absolute 定位的参照 */
}

.main-content {
  flex: 1;
  display: flex;
  flex-direction: column;
  position: relative;
  min-width: 0;
  background-color: var(--bg-chat);
}

.error-toast {
  position: absolute;
  bottom: 1.25rem;
  left: 50%;
  transform: translateX(-50%);
  padding: 0.5rem 0.875rem;
  background: var(--bg-elevated);
  border: 1px solid var(--border-strong);
  border-radius: var(--r-md);
  color: var(--fg-muted);
  font-size: var(--fs-sm);
  font-family: var(--font-mono);
  letter-spacing: 0.04em;
  max-width: 90vw;
  z-index: 10;
  animation: toastIn 0.3s var(--ease-out) both;
}

@keyframes toastIn {
  from { opacity: 0; transform: translateX(-50%) translateY(8px); }
  to   { opacity: 1; transform: translateX(-50%) translateY(0); }
}

.preview-sidebar {
  width: 0;
  min-width: 0;
  background-color: var(--bg-elevated);
  border-left: 1px solid transparent;
  transition: width 0.3s var(--ease-out), border-color 0.3s var(--ease-out);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  z-index: 20;
}

.preview-sidebar.is-open {
  width: 50%; /* 占据一半宽度,或者可以写死 600px */
  min-width: 400px;
  border-left-color: var(--border-strong);
}

/* 窄屏时预览面板全宽覆盖,避免 50%/400px 挤压聊天区溢出 */
@media (max-width: 900px) {
  .preview-sidebar {
    position: absolute;
    right: 0;
    top: 0;
    bottom: 0;
    box-shadow: -16px 0 48px rgba(0, 0, 0, 0.5);
  }
  .preview-sidebar.is-open {
    width: 100%;
    min-width: 0;
  }
}

/* 面板内容在打开/关闭动画中淡入淡出,避免被宽度压缩变形 */
.preview-header,
.preview-content {
  opacity: 0;
  transition: opacity 0.2s ease;
}
.preview-sidebar.is-open .preview-header,
.preview-sidebar.is-open .preview-content {
  opacity: 1;
  transition-delay: 0.1s;
}

.preview-header {
  height: 56px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 16px;
  border-bottom: 1px solid var(--border-strong);
  background-color: var(--bg);
  flex-shrink: 0;
}

.preview-header-left {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.preview-type-icon {
  flex-shrink: 0;
}
.preview-type-icon.word { color: #4f8ef7; }  /* Word 蓝 */
.preview-type-icon.html { color: var(--accent); }

.preview-title {
  margin: 0;
  font-size: var(--fs-base);
  font-weight: 600;
  color: var(--fg);
  white-space: nowrap;
}

.close-btn {
  background: transparent;
  border: none;
  color: var(--fg-muted);
  cursor: pointer;
  padding: 6px;
  border-radius: var(--r-md);
  display: flex;
  align-items: center;
  justify-content: center;
  transition: color var(--t-fast), background var(--t-fast);
}

.close-btn:hover {
  background: rgba(255, 255, 255, 0.08);
  color: var(--fg);
}

.preview-content {
  flex: 1;
  overflow: hidden;
  background: #ffffff; /* 预览区底色为白 */
  /* 白底与暗色主题交界处的内阴影分隔,减少生硬对比 */
  box-shadow: inset 0 1px 0 rgba(0, 0, 0, 0.15);
}
</style>