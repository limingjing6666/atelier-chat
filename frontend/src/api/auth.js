/**
 * Auth API client.
 *
 * 后端接口:
 *   POST /v1/api/user/login    body: { userName, password } → { userName, jwt }
 *   POST /v1/api/user/register body: { userName, password } → string ("注册成功")
 *
 * 成功后:
 *   - jwt 存到 localStorage(走 client.js 的 tokenStore)
 *   - userName 也存一份(给路由守卫用,不用每次解析 JWT)
 */

import { request, tokenStore } from './client';

/**
 * 登录。
 * @param {{userName: string, password: string}} creds
 * @returns {Promise<{ok: true, data: {userName, jwt}} | {ok: false, error: string, status: number}>}
 */
export async function login({ userName, password }) {
  const result = await request('/v1/api/user/login', {
    method: 'POST',
    body: { userName, password }
  });

  if (result.ok && result.data && result.data.jwt) {
    // 持久化 token 和用户名
    tokenStore.set(result.data.jwt);
    tokenStore.setUsername(result.data.userName);
  }
  return result;
}

/**
 * 注册。
 * 后端目前返回的是 string("注册成功" / "用户已经存在,无需注册")。
 * @param {{userName: string, password: string}} creds
 */
export async function register({ userName, password }) {
  const result = await request('/v1/api/user/register', {
    method: 'POST',
    body: { userName, password }
  });
  return result;
}

/**
 * 登出:清掉本地 token,跳转到 /login 由路由处理。
 */
export function logout() {
  tokenStore.clear();
}