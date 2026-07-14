import { marked } from 'marked';
import DOMPurify from 'dompurify';
import { markedHighlight } from 'marked-highlight';
import hljs from 'highlight.js';

// =====================================================================
// marked configuration (global, applied once)
// =====================================================================
marked.setOptions({
  gfm: true,        // GitHub Flavored Markdown (tables, task lists, strikethrough)
  breaks: true,     // Single \n becomes <br> (chat-friendly)
  html: false,      // Raw HTML in source is escaped (defense in depth)
  linkify: true     // Auto-detect bare URLs
});

marked.use(markedHighlight({
  langPrefix: 'hljs language-',
  highlight(code, lang) {
    const language = hljs.getLanguage(lang) ? lang : 'plaintext';
    return hljs.highlight(code, { language }).value;
  }
}));

// Force links to open safely in a new tab.
// marked v14+ 的 Renderer.link() 签名变为单个 token 对象:
//   link(token) 其中 token = { href, title, tokens, ... }
// 不再是旧版的 link(href, title, text) 三参数形式。
marked.use({
  renderer: {
    link(token) {
      // 用 this.parser.parseInline 把子 tokens 渲染成 HTML 文本
      const text = this.parser.parseInline(token.tokens);
      const title = token.title ? ` title="${token.title}"` : '';
      return `<a href="${token.href}"${title} target="_blank" rel="noopener noreferrer">${text}</a>`;
    }
  }
});

// =====================================================================
// renderMarkdown(text). Markdown -> sanitized HTML.
// =====================================================================
// Returns a string of safe HTML suitable for v-html.
// Empty input returns '' so the streaming placeholder renders cleanly.
export function renderMarkdown(text) {
  if (!text) return '';
  // Fix missing spaces after markdown headings (e.g. "###1. title" -> "### 1. title")
  // Common issue with LLM outputs where it forgets the space.
  const preprocessedText = text.replace(/^(#{1,6})(?=[^\s#])/gm, '$1 ');
  const raw = marked.parse(preprocessedText);
  return DOMPurify.sanitize(raw, {
    USE_PROFILES: { html: true },
    ADD_TAGS: ['think'],
    // Block dangerous URL schemes (javascript:, data:, vbscript:).
    // DOMPurify default already handles this; the explicit list is belt+suspenders.
    FORBID_ATTR: ['style', 'onerror', 'onload', 'onclick'],
    FORBID_TAGS: ['style', 'script', 'iframe', 'object', 'embed']
  });
}