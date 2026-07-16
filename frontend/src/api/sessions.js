/**
 * Sessions API client.
 *
 * 所有调用走 client.js 的 request(),自动带 token、401 自动跳登录。
 * 不要在这里用裸 fetch(),否则 token 不会注入。
 */

import { request } from './client';

const API_BASE = '/v1/api/sessions';

/**
 * 默认用户标识。
 * 当前 demo 阶段没有登录系统,先写死。
 * 接入登录后:从 BaseContext.getCurrentUserName() 拿,这里删掉。
 *
 * 注:已经接了登录系统的话,前端**不应该**再传 userId。
 * SessionController 从 ThreadLocal 取,这个 DEFAULT_USER_ID 不再被调用。
 * 留在这里只是兜底,如果将来有未登录路径需要临时建会话。
 */
const DEFAULT_USER_ID = 'limingjing';

// ====================================================================
// 错误处理辅助函数
// ====================================================================
/**
 * 把非 2xx 响应包装成 Error,方便调用方 try/catch。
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
    // 响应不是 JSON,忽略
  }
  throw new Error(msg);
}

// ====================================================================
// 1. 列出某用户的所有会话
// ====================================================================
/**
 * @returns {Promise<{ok: true, data: Array} | {ok: false, status, error}>}
 */
export async function listSessions(userId = DEFAULT_USER_ID) {
  // 注意:带不带 userId 都行,但 token 必须有(后端从 ThreadLocal 取)
  // 这里保留 userId 参数是为了兼容老调用点,实际上后端会忽略它
  return request(`${API_BASE}?userId=${encodeURIComponent(userId)}`, {
    method: 'GET'
  }).then(r => r.ok ? r.data : Promise.reject(new Error(r.error)));
}

// ====================================================================
// 2. 新建一个会话
// ====================================================================
/**
 * 后端从 ThreadLocal 取 username,前端不需要也不应该传 userId。
 * 这里保持空 body 调用。
 * 可以通过 URL 参数传入 soulId，用于绑定会话的灵魂。
 * @param {string} soulId 可选的灵魂 ID
 * @returns {Promise<{ok: true, data: ChatSession} | ...>}
 */
export async function createSession(soulId = null) {
  const url = soulId ? `${API_BASE}?soulId=${encodeURIComponent(soulId)}` : API_BASE;
  return request(url, {
    method: 'POST',
    body: {}                  // 后端忽略 body,从 ThreadLocal 取
  }).then(r => r.ok ? r.data : Promise.reject(new Error(r.error)));
}

// ====================================================================
// 3. 查一个会话的元数据
// ====================================================================
/**
 * @param {string} sessionId
 * @returns {Promise<Object|null>} 不存在或无权访问时返回 null(而不是抛错)
 */
export async function getSession(sessionId) {
  const r = await request(`${API_BASE}/${encodeURIComponent(sessionId)}`);
  if (r.status === 404 || r.status === 403) return null;
  if (!r.ok) throw new Error(r.error);
  return r.data;
}

// ====================================================================
// 4. 查一个会话的完整历史消息(切会话时用)
// ====================================================================
/**
 * @param {string} sessionId
 * @returns {Promise<Array|null>} 消息列表,按时间正序。sessionId 不存在或无权访问返回 null
 */
export async function getSessionMessages(sessionId) {
  const r = await request(`${API_BASE}/${encodeURIComponent(sessionId)}/message`);
  if (r.status === 404 || r.status === 403) return null;
  if (!r.ok) throw new Error(r.error);
  return r.data;
}

// ====================================================================
// 5. 改名
// ====================================================================
/**
 * @param {string} sessionId
 * @param {string} title
 */
export async function renameSession(sessionId, title) {
  const r = await request(`${API_BASE}/${encodeURIComponent(sessionId)}`, {
    method: 'PATCH',
    body: { title }
  });
  if (!r.ok) throw new Error(r.error);
  return r.data;
}

// ====================================================================
// 6. 删除会话
// ====================================================================
/**
 * @param {string} sessionId
 * @returns {Promise<boolean>} 是否真的删了一条(false = id 不存在或无权访问)
 */
export async function deleteSession(sessionId) {
  const r = await request(`${API_BASE}/${encodeURIComponent(sessionId)}`, {
    method: 'DELETE'
  });
  if (r.status === 404 || r.status === 403) return false;
  if (!r.ok) throw new Error(r.error);
  return true;
}

// ====================================================================
// 7. 上传临时会话文件
// ====================================================================
/**
 * @param {string} sessionId
 * @param {FormData} formData 包含 'file' 的 FormData 对象
 */
export async function uploadSessionFile(sessionId, formData) {
  // 注意：对于 FormData，不能设 Content-Type 为 application/json，
  // 必须让 fetch 自动设置 multipart/form-data 并附带 boundary。
  // client.js 中的 request 默认如果传了 body 对象会 stringify。
  // 我们需要确保底层 client.js 不会错误地处理 FormData。
  // 这里的 request 已经支持传入 FormData 时自动处理。
  const r = await request(`${API_BASE}/${encodeURIComponent(sessionId)}/files`, {
    method: 'POST',
    body: formData,
    isFormData: true // 通知 client.js 这是一个 FormData
  });
  if (!r.ok) throw new Error(r.error || '上传失败');
  return r.data;
}