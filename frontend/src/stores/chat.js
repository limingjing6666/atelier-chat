import { defineStore } from 'pinia';
import { ref, reactive } from 'vue';
import { streamChat } from '@/api/chat';
import { createSession, getSessionMessages, deleteSession } from '@/api/sessions';

const ACTIVE_KEY = 'atelier.activeSessionId';

export const useChatStore = defineStore('chat', () => {
  const messages = ref([]);
  const isStreaming = ref(false);
  const error = ref(null);
  const sessionId = ref(localStorage.getItem(ACTIVE_KEY) || null);
  const pendingSoulId = ref(null); // 等待创建会话时选择的 Soul

  let abortController = null;

  async function ensureSession() {
    if (sessionId.value) return sessionId.value;
    const s = await createSession(pendingSoulId.value);
    sessionId.value = s.id;
    localStorage.setItem(ACTIVE_KEY, s.id);
    return s.id;
  }

  function loadHistoryIntoMessages(history) {
    messages.value = history.map((m, i) => reactive({
      id: Date.now() + i,
      role: m.role,
      content: m.content,
      streaming: false
    }));
  }

  async function send(payload) {
    let prompt = "";
    let files = [];
    if (typeof payload === 'string') {
      prompt = payload.trim();
    } else if (payload && typeof payload === 'object') {
      prompt = (payload.text || '').trim();
      files = payload.files || [];
    }

    if (!prompt && files.length === 0) return;
    if (isStreaming.value) return;

    let sid;
    try {
      sid = await ensureSession();
    } catch (err) {
      error.value = '创建会话失败: ' + err.message;
      return;
    }

    const userMsg = reactive({
      id: Date.now(),
      role: 'user',
      content: prompt,
      files: files, // 附带的文件信息
      streaming: false
    });
    messages.value.push(userMsg);

    const aiMsg = reactive({
      id: Date.now() + 1,
      role: 'ai',
      content: '',
      streaming: true
    });
    messages.value.push(aiMsg);

    isStreaming.value = true;
    error.value = null;
    abortController = new AbortController();

    try {
      await streamChat({
        sessionId: sid,
        userMessage: prompt,
        signal: abortController.signal,
        onToken: (token) => {
          aiMsg.content += token;
        },
        onError: (err) => {
          error.value = err.message || 'Stream failed';
        }
      });
    } finally {
      aiMsg.streaming = false;
      isStreaming.value = false;
      abortController = null;
      
      // 移除因为纯工具调用或意外导致的空回复，防止产生幽灵空头像
      if (!aiMsg.content || !aiMsg.content.trim()) {
        const idx = messages.value.findIndex(m => m.id === aiMsg.id);
        if (idx !== -1) messages.value.splice(idx, 1);
      }
    }
  }

  async function switchSession(id) {
    if (!id || id === sessionId.value) return;
    cancel();
    error.value = null;

    try {
      const history = await getSessionMessages(id);
      if (history === null) {
        localStorage.removeItem(ACTIVE_KEY);
        sessionId.value = null;
        messages.value = [];
        return;
      }
      sessionId.value = id;
      localStorage.setItem(ACTIVE_KEY, id);
      loadHistoryIntoMessages(history);
    } catch (err) {
      error.value = '加载会话失败: ' + err.message;
    }
  }

  async function newSession() {
    cancel();
    error.value = null;
    sessionId.value = null;
    pendingSoulId.value = null;
    localStorage.removeItem(ACTIVE_KEY);
    messages.value = [];
  }

  async function deleteCurrent() {
    if (!sessionId.value) return;
    cancel();
    const idToDelete = sessionId.value;
    try {
      await deleteSession(idToDelete);
    } catch (err) {
      error.value = '删除失败: ' + err.message;
      return;
    }
    sessionId.value = null;
    localStorage.removeItem(ACTIVE_KEY);
    messages.value = [];
  }

  function cancel() {
    if (abortController) {
      abortController.abort();
      abortController = null;
    }
    isStreaming.value = false;
  }

  function clearState() {
    cancel();
    error.value = null;
    sessionId.value = null;
    pendingSoulId.value = null;
    messages.value = [];
    localStorage.removeItem(ACTIVE_KEY);
  }

  if (sessionId.value) {
    (async () => {
      try {
        const history = await getSessionMessages(sessionId.value);
        if (history === null) {
          localStorage.removeItem(ACTIVE_KEY);
          sessionId.value = null;
          return;
        }
        if (history.length === 0) {
          try {
            await deleteSession(sessionId.value);
          } catch { /* noop */ }
          localStorage.removeItem(ACTIVE_KEY);
          sessionId.value = null;
          return;
        }
        loadHistoryIntoMessages(history);
      } catch {
        // network/backend down, don't block
      }
    })();
  }

  return {
    messages,
    isStreaming,
    error,
    sessionId,
    pendingSoulId,
    send,
    switchSession,
    newSession,
    deleteCurrent,
    cancel,
    clearState
  };
});
