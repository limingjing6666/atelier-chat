/**
 * Chat API client (SSE 流式对话).
 *
 * 用 fetch + ReadableStream + TextDecoderStream 处理 SSE。
 * 不走 client.js 的 request() 因为后者解析 JSON,SSE 是 text/event-stream。
 * 但 fetch options 走 buildAuthedOptions() 自动塞 authentication header。
 *
 * 后端:
 *   POST /api/seq  body: sessionId + userMessage(form-encoded)
 *   produces: text/event-stream;charset=UTF-8
 *
 * SSE 事件格式(Spring SseEmitter.send(token) 默认):
 *   data: <token>\n\n
 *
 * 关于编码:
 *   TextDecoderStream 内部用 TextDecoder('utf-8') 解码,
 *   处理多字节字符跨 chunk 的情况(自动 buffer 不完整序列)。
 *   字节流本身是浏览器原生拿到的原始字节,不会被预先转码。
 */

import { buildAuthedOptions } from './client';
import { createParser } from 'eventsource-parser';

const API_BASE = '/api';

/**
 * Stream a chat completion from the backend.
 *
 * @param {Object}   opts
 * @param {string}   opts.sessionId    Server-side session ID (= memoryId in LangChain4j)
 * @param {string}   opts.userMessage  The prompt
 * @param {Function} opts.onToken      Called with each token string
 * @param {Function} [opts.onDone]     Called once when stream completes
 * @param {Function} [opts.onError]    Called with Error on network/parse failure
 * @param {AbortSignal} [opts.signal]  Cancel the stream
 * @returns {Promise<void>}
 */
export async function streamChat({ sessionId, userMessage, onToken, onDone, onError, signal }) {
  // form-encoded body
  const body = new URLSearchParams({ sessionId, userMessage }).toString();

  // 关键:走 buildAuthedOptions,自动塞 authentication header
  const opts = buildAuthedOptions({
    method: 'POST',
    headers: {
      'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8',
      'Accept': 'text/event-stream'
    },
    formEncoded: true,         // 告诉 helper:body 已经是字符串,不要再 JSON.stringify
    body,
    signal
  });

  let response;
  try {
    response = await fetch(`${API_BASE}/seq`, opts);
  } catch (err) {
    if (err.name === 'AbortError') return;          // expected on cancel
    onError?.(err);
    return;
  }

  // 401:token 无效 → 跳登录(由 client.js 集中处理,但这里是 SSE,不走 request(),
  // 所以这里手动处理)
  if (response.status === 401) {
    localStorage.removeItem('atelier.token');
    localStorage.removeItem('atelier.username');
    if (!window.location.pathname.startsWith('/login')) {
      window.location.href = '/login';
    }
    onError?.(new Error('登录已过期,请重新登录'));
    return;
  }

  if (!response.ok || !response.body) {
    const err = new Error(`HTTP ${response.status} ${response.statusText}`);
    onError?.(err);
    return;
  }

  const reader = response.body.getReader();
  const decoder = new TextDecoder('utf-8');

  // 初始化 eventsource-parser (版本 3.x 要求传对象)
  const parser = createParser({
    onEvent(event) {
      if (event.data !== undefined) {
        try {
          // 后端现在发送的是 JSON 包装的格式: {"text": "..."}，以防止多行文本破坏 SSE 格式
          const payload = JSON.parse(event.data);
          onToken?.(payload.text || '');
        } catch (e) {
          // 兼容之前的纯文本格式或工具调用格式
          onToken?.(event.data);
        }
      }
    }
  });

  try {
    while (true) {
      const { value, done } = await reader.read();
      if (done) break;
      parser.feed(decoder.decode(value, { stream: true }));
    }
    // No trailing data flush needed, parser handles it.
    onDone?.();
  } catch (err) {
    if (err.name === 'AbortError') return;
    onError?.(err);
  } finally {
    try { reader.releaseLock(); } catch { /* noop */ }
  }
}