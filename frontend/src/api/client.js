/**
 * HTTP client wrapper.
 *
 * 把 fetch 包一层,统一做三件事:
 *   1. 自动从 localStorage 拿 token,塞到请求头(后端 JwtTokenInterceptor 读 "authentication" 头)
 *   2. 收到 401 → 清掉本地 token + 跳到 /login
 *   3. 统一错误处理(网络错误 / 非 2xx / 后端返回 error 字段)
 *
 * 其他 API 模块(api/chat.js, api/sessions.js, api/auth.js)都通过这个 client 发请求,
 * 不要直接 import fetch。
 *
 * 用法分两种:
 *   - 普通 JSON 请求:用 request(),自动解析 JSON、自动处理 401
 *   - SSE 流式响应:用 buildAuthedOptions() 拿带 token 的 fetch options,
 *                  配合原生 fetch() 处理 ReadableStream(不解析 JSON)
 */

const TOKEN_KEY = 'atelier.token';
const USERNAME_KEY = 'atelier.username';

export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (token) => localStorage.setItem(TOKEN_KEY, token),
  clear: () => {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USERNAME_KEY);
  },
  // 用户名(从登录响应里存的,方便路由守卫快速判断"已登录")
  getUsername: () => localStorage.getItem(USERNAME_KEY),
  setUsername: (name) => localStorage.setItem(USERNAME_KEY, name)
};

/**
 * 把调用方传的 opts 拼成"自动带 token"的 fetch options。
 *
 * 转换逻辑:
 *   - 注入 authentication header(如果 tokenStore 有 token)
 *   - 如果 body 是普通对象且没显式 formEncoded,自动 JSON.stringify 并补 Content-Type
 *   - 其他原样返回
 *
 * 用于 SSE 这种"我要拿原始 Response 读流"的场景。
 */
export function buildAuthedOptions(opts = {}) {
  const headers = { ...(opts.headers || {}) };

  // 自动带 token
  const token = tokenStore.get();
  if (token) {
    headers.authentication = token;
  }

  let body = opts.body;
  const isFormEncoded = opts.formEncoded === true;

  if (
    body &&
    typeof body === 'object' &&
    !(body instanceof FormData) &&
    !isFormEncoded
  ) {
    headers['Content-Type'] = headers['Content-Type'] || 'application/json';
    body = JSON.stringify(body);
  }

  // formEncoded 时 body 已经是 URLSearchParams 字符串,不动
  return { ...opts, headers, body };
}

/**
 * 统一的 fetch 包装(JSON 响应)。
 *
 * @param {string} url   后端接口路径,不含 base(会自动拼 /api/...)
 * @param {Object} opts  同原生 fetch opts,会自动补 headers 和 base
 * @returns {Promise<{ok: true, data: any, status: number} | {ok: false, status: number, error: string}>}
 */
export async function request(url, opts = {}) {
  const finalOpts = buildAuthedOptions(opts);

  let response;
  try {
    response = await fetch(`/api${url}`, finalOpts);
  } catch (err) {
    // 网络层错误(断网、DNS 挂等)
    return { ok: false, status: 0, error: `网络错误: ${err.message}` };
  }

  // 401:token 无效 / 过期 / 缺失
  if (response.status === 401) {
    tokenStore.clear();
    // 避免在登录页重复跳
    if (!window.location.pathname.startsWith('/login')) {
      window.location.href = '/login';
    }
    return { ok: false, status: 401, error: '登录已过期,请重新登录' };
  }

  // 403:有 token 但权限不够
  if (response.status === 403) {
    return { ok: false, status: 403, error: '无权访问此资源' };
  }

  // 其他非 2xx
  if (!response.ok) {
    let msg = `HTTP ${response.status} ${response.statusText}`;
    try {
      const body = await response.json();
      if (body && (body.error || body.msg)) msg = body.error || body.msg;
    } catch {
      // 响应不是 JSON,忽略
    }
    return { ok: false, status: response.status, error: msg };
  }

  // 2xx:尝试解析 JSON
  let data = null;
  const contentType = response.headers.get('content-type') || '';
  if (contentType.includes('application/json')) {
    data = await response.json();
  } else if (response.status !== 204) {
    data = await response.text();
  }

  return { ok: true, data, status: response.status };
}