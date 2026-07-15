import { request } from './client';

/**
 * 创建知识库
 */
export async function createKnowledgeBase(name, description) {
  const params = new URLSearchParams();
  params.append('name', name);
  if (description) {
    params.append('description', description);
  }
  
  const res = await request('/v1/api/kb', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/x-www-form-urlencoded'
    },
    body: params,
    formEncoded: true
  });
  if (!res.ok) throw new Error(res.error);
  return res.data;
}

/**
 * 列出当前用户的所有知识库
 */
export async function listKnowledgeBases() {
  const res = await request('/v1/api/kb');
  if (!res.ok) throw new Error(res.error);
  return res.data;
}

/**
 * 删除知识库
 */
export async function deleteKnowledgeBase(kbId) {
  const res = await request(`/v1/api/kb/${kbId}`, { method: 'DELETE' });
  if (!res.ok) throw new Error(res.error);
  return res.data;
}

/**
 * 上传文档
 */
export async function uploadDocument(kbId, file) {
  const formData = new FormData();
  formData.append('file', file);
  
  const res = await request(`/v1/api/kb/${kbId}/documents`, {
    method: 'POST',
    body: formData
  });
  if (!res.ok) throw new Error(res.error);
  return res.data;
}

/**
 * 列出知识库下的所有文档
 */
export async function listDocuments(kbId) {
  const res = await request(`/v1/api/kb/${kbId}/documents`);
  if (!res.ok) throw new Error(res.error);
  return res.data;
}

/**
 * 删除文档
 */
export async function deleteDocument(kbId, docId) {
  const res = await request(`/v1/api/kb/${kbId}/documents/${docId}`, { method: 'DELETE' });
  if (!res.ok) throw new Error(res.error);
  return res.data;
}
