<script setup>
/**
 * ChatView. The single chat page. Composes layout chrome + chat components
 * and owns the chat stream lifecycle via useChatStream().
 */
import { computed, ref, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import Sidebar from '@/components/layout/Sidebar.vue';
import BrandHeader from '@/components/layout/BrandHeader.vue';
import MessageList from '@/components/chat/MessageList.vue';
import ChatInput from '@/components/chat/ChatInput.vue';
import { storeToRefs } from 'pinia';
import { useChatStore } from '@/stores/chat';
import { useAuthStore } from '@/stores/auth';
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

// Ref to ChatInput so prompt starters can fill it
const inputRef = ref(null);

// Ref to Sidebar so we can refresh its list after operations
const sidebarRef = ref(null);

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
</script>

<template>
  <div class="page-layout">
    <Sidebar
      ref="sidebarRef"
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
      />

      <MessageList :messages="messages" @pick-prompt="(t) => inputRef?.setText(t)" />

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
  </div>
</template>

<style scoped>
.page-layout {
  display: flex;
  height: 100dvh;
  width: 100vw;
  overflow: hidden;
  background-color: var(--bg);
}

.main-content {
  flex: 1;
  display: flex;
  flex-direction: column;
  position: relative;
  min-width: 0;
  background-color: #17181c;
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
}
</style>