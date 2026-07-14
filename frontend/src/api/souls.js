import { request } from './client';

const API_BASE = '/v1/api/souls';

/**
 * 列出当前用户的所有 Soul
 */
export async function listSouls() {
  const r = await request(API_BASE, { method: 'GET' });
  if (!r.ok) throw new Error(r.error);
  return r.data;
}

/**
 * 创建新的 Soul
 * @param {string} name 
 * @param {string} content 
 */
export async function createSoul(name, content) {
  const r = await request(API_BASE, {
    method: 'POST',
    body: { name, content }
  });
  if (!r.ok) throw new Error(r.error);
  return r.data;
}

/**
 * 获取单个 Soul
 * @param {string} id 
 */
export async function getSoul(id) {
  const r = await request(`${API_BASE}/${encodeURIComponent(id)}`, { method: 'GET' });
  if (r.status === 404 || r.status === 403) return null;
  if (!r.ok) throw new Error(r.error);
  return r.data;
}

/**
 * 更新 Soul
 * @param {string} id 
 * @param {string} name 
 * @param {string} content 
 */
export async function updateSoul(id, name, content) {
  const r = await request(`${API_BASE}/${encodeURIComponent(id)}`, {
    method: 'PATCH',
    body: { name, content }
  });
  if (!r.ok) throw new Error(r.error);
  return r.data;
}

/**
 * 删除 Soul
 * @param {string} id 
 */
export async function deleteSoul(id) {
  const r = await request(`${API_BASE}/${encodeURIComponent(id)}`, {
    method: 'DELETE'
  });
  if (r.status === 404 || r.status === 403) return false;
  if (!r.ok) throw new Error(r.error);
  return true;
}
