import { ref, reactive } from 'vue';
import { streamChat } from '@/api/chat';
import { createSession, getSessionMessages, deleteSession } from '@/api/sessions';

/**
 * useChatStream. Owns chat message state + the in-flight stream.
 *
 * 之前的版本：本地维护 userPrefix + counter 拼出 memoryId。
 * 现在的版本：sessionId 由后端生成，前端只是引用。
 *
 * 调用模型：
 *   - send(text):      如果没有 active session，先 POST 创建（懒加载）；再 POST /seq 流式对话
 *   - switchSession(id): GET 历史消息 → 填进 messages
 *   - newSession():    只清本地状态，不发请求（懒加载策略）
 *   - deleteCurrent(): DELETE 当前会话 → 清空
 *
 * sessionId === memoryId === chat_memories._id，三者等价。
 *
 * 懒加载策略（关键）：
 *   - 用户点"新对话" → 只清 messages 和 sessionId，不创建后端会话
 *   - 用户发第一条消息 → ensureSession() 才创建
 *   - 这样连点 10 次"新对话"也不会在 DB 留下 10 条空记录
 */

const ACTIVE_KEY = 'atelier.activeSessionId';

export function useChatStream() {
  const messages = ref([]);
  const isStreaming = ref(false);
  const error = ref(null);
  const sessionId = ref(localStorage.getItem(ACTIVE_KEY) || null);

  let abortController = null;

  // ------------------------------------------------------------------
  // 内部工具
  // ------------------------------------------------------------------

  /**
   * 确保有激活的 sessionId。
   * 如果没有（首次访问、或刚删掉当前会话），就创建一个新的。
   */
  async function ensureSession() {
    if (sessionId.value) return sessionId.value;
    const s = await createSession();
    sessionId.value = s.id;
    localStorage.setItem(ACTIVE_KEY, s.id);
    return s.id;
  }

  /**
   * 把后端返回的历史消息填充到 messages。
   * 用 reactive() 包装确保后续编辑也能触发响应式（虽然这里不会再编辑历史）。
   */
  function loadHistoryIntoMessages(history) {
    messages.value = history.map((m, i) => reactive({
      id: Date.now() + i,
      role: m.role,
      content: m.content,
      streaming: false
    }));
  }

  // ------------------------------------------------------------------
  // Actions
  // ------------------------------------------------------------------

  /** Send a prompt and stream the AI reply token-by-token. */
  async function send(text) {
    const prompt = text.trim();
    if (!prompt || isStreaming.value) return;

    // 1. 确保有 sessionId（没有就建一个）
    let sid;
    try {
      sid = await ensureSession();
    } catch (err) {
      error.value = '创建会话失败: ' + err.message;
      return;
    }

    // 2. Push user message + placeholder AI message
    const userMsg = reactive({
      id: Date.now(),
      role: 'user',
      content: prompt,
      streaming: false
    });
    messages.value.push(userMsg);

    // CRITICAL: aiMsg 必须用 reactive() 包。普通对象 push 后再 mutate 会绕过 Vue 的 Proxy set trap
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
        sessionId: sid,           // 字段名对齐后端 @RequestParam("sessionId")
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
    }
  }

  /**
   * 切到一个已存在的会话。
   * 会清空当前 messages 然后从后端拉历史填进去。
   */
  async function switchSession(id) {
    if (!id || id === sessionId.value) return;
    cancel();
    error.value = null;

    try {
      const history = await getSessionMessages(id);
      if (history === null) {
        // 后端说这个 id 不存在（可能被删了）→ 清掉 localStorage 重建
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

  /**
   * 新建一个空会话并切过去。
   *
   * 关键决定：这里不发请求！
   * 用户点"新对话"按钮时，只清本地状态。
   * 后端会话要到真正发第一条消息时（ensureSession）才创建。
   *
   * 为什么：
   *   - 否则用户连点 10 次"新对话"就在 chat_sessions 里产生 10 条空记录
   *   - 侧栏只该展示"有内容的会话"，跟 ChatGPT / Claude 行为一致
   *   - 草稿(打了字没发)不算会话
   *
   * sessionId 在这里置为 null,表示"没有激活会话"。
   * 侧栏 active-id 也是 null,不会高亮任何一条。
   * 等用户发消息时,ensureSession() 会创建并回填 sessionId。
   */
  async function newSession() {
    cancel();
    error.value = null;
    sessionId.value = null;
    localStorage.removeItem(ACTIVE_KEY);
    messages.value = [];
  }

  /**
   * 删除当前激活的会话。
   * 删完清空 messages + sessionId，让用户回到"全新空状态"。
   * 注意：不自动跳到其他会话，由 ChatView 决定下一步行为。
   */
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

  /** Cancel the in-flight stream, if any. */
  function cancel() {
    if (abortController) {
      abortController.abort();
      abortController = null;
    }
    isStreaming.value = false;
  }

  // ------------------------------------------------------------------
  // 初始化：如果 localStorage 里有激活 sessionId，尝试加载它的历史
  // ------------------------------------------------------------------
  if (sessionId.value) {
    (async () => {
      try {
        const history = await getSessionMessages(sessionId.value);
        if (history === null) {
          // 后端说这个 id 不存在了（被删了 / DB 被清），清掉 localStorage
          localStorage.removeItem(ACTIVE_KEY);
          sessionId.value = null;
          return;
        }
        if (history.length === 0) {
          // 兼容老 bug 产物：localStorage 里有 id 但后端会话是空的（早期版本会创建空会话）。
          // 这里主动清掉，避免侧栏里挂着无意义的空条目。
          // 静默失败可以接受（如果后端拒删就算了）。
          try {
            await deleteSession(sessionId.value);
          } catch { /* noop */ }
          localStorage.removeItem(ACTIVE_KEY);
          sessionId.value = null;
          return;
        }
        loadHistoryIntoMessages(history);
      } catch {
        // 网络/后端挂了，不阻塞 UI
      }
    })();
  }

  return {
    // state
    messages,
    isStreaming,
    error,
    sessionId,
    // actions
    send,
    switchSession,
    newSession,
    deleteCurrent,
    cancel
  };
}