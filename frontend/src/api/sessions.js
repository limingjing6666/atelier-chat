/**
 * Sessions API client.
 *
 * 与 chat.js 同级，所有会话元数据相关的网络请求都走这里。
 *
 * 后端基址：/v1/api/sessions
 * Vite dev proxy 把 /v1/* 透传到 localhost:8080（参考 vite.config.js）。
 *
 * 约定：
 *   - 所有函数返回 Promise
 *   - 失败抛 Error，调用方用 try/catch 处理
 *   - 参数 userId 都有默认值 "limingjing"，将来接登录时再换
 */

const API_BASE = '/v1/api/sessions';

/**
 * 默认用户标识。
 * 当前 demo 阶段没有登录系统，先写死。
 * 接入登录后：从 localStorage / cookie / store 拿真实 userId。
 */
const DEFAULT_USER_ID = 'limingjing';

// ====================================================================
// 错误处理辅助函数
// ====================================================================
/**
 * 把非 2xx 响应包装成 Error，方便调用方 try/catch。
 * @param {Response} res
 */
async function ensureOk(res) {
  if (res.ok) return res;
  // 尝试读出后端返回的错误消息
  let msg = `HTTP ${res.status} ${res.statusText}`;
  try {
    const body = await res.json();
    if (body && body.error) msg += `: ${body.error}`;
  } catch {
    // 响应不是 JSON，忽略
  }
  throw new Error(msg);
}

// ====================================================================
// 1. 列出某用户的所有会话
// ====================================================================
/**
 * @param {string} [userId]
 * @returns {Promise<Array<{id, userId, title, createTime, updateTime, messageCount, preview}>>}
 */
export async function listSessions(userId = DEFAULT_USER_ID) {
  const res = await fetch(`${API_BASE}?userId=${encodeURIComponent(userId)}`);
  await ensureOk(res);
  return res.json();
}

// ====================================================================
// 2. 新建一个会话
// ====================================================================
/**
 * @param {string} [userId]
 * @returns {Promise<{id, userId, title, createTime, updateTime, messageCount, preview}>}
 *   返回值里的 id 就是后续要用的 sessionId
 */
export async function createSession(userId = DEFAULT_USER_ID) {
  const res = await fetch(API_BASE, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ userId })
  });
  await ensureOk(res);
  return res.json();
}

// ====================================================================
// 3. 查一个会话的元数据
// ====================================================================
/**
 * @param {string} sessionId
 * @returns {Promise<Object|null>} 不存在时返回 null（而不是抛错）
 */
export async function getSession(sessionId) {
  const res = await fetch(`${API_BASE}/${encodeURIComponent(sessionId)}`);
  if (res.status === 404) return null;
  await ensureOk(res);
  return res.json();
}

// ====================================================================
// 4. 查一个会话的完整历史消息（切会话时用）
// ====================================================================
/**
 * @param {string} sessionId
 * @returns {Promise<Array<{role: 'user'|'ai', content: string}>>}
 *   返回的消息按时间正序排列（最早的在前）。
 *   sessionId 不存在时返回 null（前端应 fallback 到空状态）。
 */
export async function getSessionMessages(sessionId) {
  const res = await fetch(`${API_BASE}/${encodeURIComponent(sessionId)}/message`);
  if (res.status === 404) return null;
  await ensureOk(res);
  return res.json();
}

// ====================================================================
// 5. 改名
// ====================================================================
/**
 * @param {string} sessionId
 * @param {string} title
 */
export async function renameSession(sessionId, title) {
  const res = await fetch(`${API_BASE}/${encodeURIComponent(sessionId)}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ title })
  });
  await ensureOk(res);
  return res.json();
}

// ====================================================================
// 6. 删除会话
// ====================================================================
/**
 * @param {string} sessionId
 * @returns {Promise<boolean>} 是否真的删了一条（false = id 不存在）
 */
export async function deleteSession(sessionId) {
  const res = await fetch(`${API_BASE}/${encodeURIComponent(sessionId)}`, {
    method: 'DELETE'
  });
  if (res.status === 404) return false;
  await ensureOk(res);
  return true;
}