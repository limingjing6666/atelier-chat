/**
 * Chat API client.
 *
 * All backend endpoints live behind the Vite dev proxy at /api/*
 * (see vite.config.js). In production, /api is reverse-proxied to the
 * Spring Boot service.
 *
 * To add a new endpoint, export a new function here. Keep all network
 * calls in this folder so callers don't import fetch() directly.
 */

const API_BASE = '/api';

/**
 * Stream a chat completion from the backend.
 *
 * POST /api/seq with form-encoded body (avoids URL-length limit on long messages).
 * Reads the SSE response chunk-by-chunk via fetch + ReadableStream so we can
 * cancel cleanly via AbortController.
 *
 * Spring's SseEmitter.send(token) emits default 'message' events of the form:
 *     data: <token>\n\n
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
  let response;
  try {
    response = await fetch(`${API_BASE}/seq`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8',
        'Accept': 'text/event-stream'
      },
      body: new URLSearchParams({ sessionId, userMessage }).toString(),
      signal
    });
  } catch (err) {
    if (err.name === 'AbortError') return;          // expected on cancel
    onError?.(err);
    return;
  }

  if (!response.ok || !response.body) {
    const err = new Error(`HTTP ${response.status} ${response.statusText}`);
    onError?.(err);
    return;
  }

  const reader = response.body.getReader();
  const decoder = new TextDecoder('utf-8');
  let buffer = '';

  try {
    while (true) {
      const { value, done } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true });

      // SSE events are separated by a blank line (\n\n).
      // Split, keep the trailing partial chunk in buffer.
      let splitIdx;
      while ((splitIdx = buffer.indexOf('\n\n')) !== -1) {
        const rawEvent = buffer.slice(0, splitIdx);
        buffer = buffer.slice(splitIdx + 2);
        const data = parseSseData(rawEvent);
        if (data !== null) onToken?.(data);
      }
    }

    // Flush any trailing data without a final blank line.
    if (buffer.trim().length > 0) {
      const data = parseSseData(buffer);
      if (data !== null) onToken?.(data);
    }

    onDone?.();
  } catch (err) {
    if (err.name === 'AbortError') return;
    onError?.(err);
  } finally {
    try { reader.releaseLock(); } catch { /* noop */ }
  }
}

/**
 * Extract the concatenated `data:` payload from one raw SSE event block.
 * Returns null if the event has no data lines (e.g. comments, retries).
 */
function parseSseData(rawEvent) {
  const lines = rawEvent.split('\n');
  const dataLines = [];
  for (const line of lines) {
    if (line.startsWith('data:')) {
      // Per spec: strip leading single space if present.
      dataLines.push(line.slice(5).replace(/^ /, ''));
    }
    // We intentionally ignore `event:`, `id:`, `retry:`, and `:` comments.
  }
  return dataLines.length > 0 ? dataLines.join('\n') : null;
}