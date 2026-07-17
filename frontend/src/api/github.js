import { request } from './client';

const API_BASE = '/v1/api/github';

/**
 * 查询当前用户 GitHub Token 绑定状态
 * @returns {Promise<{bound: boolean, githubLogin?: string, enabled?: boolean, createTime?: string, lastCheckTime?: string}>}
 */
export async function getStatus() {
  const r = await request(`${API_BASE}/status`, { method: 'GET' });
  if (!r.ok) throw new Error(r.error);
  return r.data;
}

/**
 * 绑定 / 更新 GitHub Token
 * @param {string} token Fine-grained PAT
 */
export async function bindToken(token) {
  const r = await request(`${API_BASE}/bind`, {
    method: 'POST',
    body: { token }
  });
  if (!r.ok) throw new Error(r.error);
  return r.data;
}

/**
 * 解绑 GitHub Token
 */
export async function unbindToken() {
  const r = await request(`${API_BASE}/bind`, { method: 'DELETE' });
  if (!r.ok) throw new Error(r.error);
  return r.data;
}

/**
 * 测试当前 Token 是否可用,顺便返回 GitHub 资料
 */
export async function testToken() {
  const r = await request(`${API_BASE}/test`, { method: 'GET' });
  if (!r.ok) throw new Error(r.error);
  return r.data;
}
