import { Marked } from 'marked';
import DOMPurify from 'dompurify';
import hljs from 'highlight.js';

// =====================================================================
// Create a new Marked instance to avoid Vite HMR plugin pollution
// =====================================================================
const markedInstance = new Marked({
  gfm: true,        // GitHub Flavored Markdown
  breaks: true,     // Single \n becomes <br>
  html: false,      // Raw HTML in source is escaped
});

markedInstance.use({
  renderer: {
    code(token) {
      const lang = (token.lang || '').toLowerCase();
      const language = hljs.getLanguage(lang) ? lang : 'plaintext';
      const highlighted = hljs.highlight(token.text, { language }).value;
      
      let html = `<pre><code class="hljs language-${language}">${highlighted}</code></pre>`;
      
      // macOS style header
      const headerHtml = `
        <div class="code-block-header">
          <div class="mac-dots">
            <span class="dot red"></span>
            <span class="dot yellow"></span>
            <span class="dot green"></span>
          </div>
          <div class="code-lang">${lang || 'text'}</div>
        </div>
      `;

      // Inject Preview button for HTML-like languages
      if (lang === 'html' || lang === 'vue' || lang === 'react') {
        // Base64 encode the code to avoid breaking HTML attributes
        const b64Code = typeof window !== 'undefined' ? btoa(unescape(encodeURIComponent(token.text))) : '';
        html = `<div class="code-block-wrapper has-preview">
                  ${headerHtml}
                  <div class="code-block-body">
                    ${html}
                  </div>
                  <div class="preview-action-bar">
                    <button class="preview-html-btn" data-code="${b64Code}">
                      <svg xmlns="http://www.w3.org/2000/svg" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" style="margin-right: 4px;"><polygon points="5 3 19 12 5 21 5 3"></polygon></svg>
                      Run & Preview Webpage
                    </button>
                  </div>
                </div>`;
      } else {
        html = `<div class="code-block-wrapper">
                  ${headerHtml}
                  <div class="code-block-body">
                    ${html}
                  </div>
                </div>`;
      }
      return html;
    },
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
  const raw = markedInstance.parse(preprocessedText);
  return DOMPurify.sanitize(raw, {
    USE_PROFILES: { html: true, svg: true },
    ADD_TAGS: ['think'],
    ADD_ATTR: ['data-code'],
    // Block dangerous URL schemes (javascript:, data:, vbscript:).
    // DOMPurify default already handles this; the explicit list is belt+suspenders.
    FORBID_ATTR: ['style', 'onerror', 'onload', 'onclick'],
    FORBID_TAGS: ['style', 'script', 'iframe', 'object', 'embed']
  });
}