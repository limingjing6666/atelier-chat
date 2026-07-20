import { Marked } from 'marked';
import DOMPurify from 'dompurify';

// highlight.js 按需注册:全量 import 会打包 ~190 种语言(约 900KB),
// 这里只注册聊天场景中常见的语言,大幅减小 chunk 体积。
import hljs from 'highlight.js/lib/core';
import javascript from 'highlight.js/lib/languages/javascript';
import typescript from 'highlight.js/lib/languages/typescript';
import python from 'highlight.js/lib/languages/python';
import java from 'highlight.js/lib/languages/java';
import xml from 'highlight.js/lib/languages/xml'; // 覆盖 html / vue / react(jsx 由 javascript 覆盖)
import css from 'highlight.js/lib/languages/css';
import json from 'highlight.js/lib/languages/json';
import bash from 'highlight.js/lib/languages/bash';
import sql from 'highlight.js/lib/languages/sql';
import yaml from 'highlight.js/lib/languages/yaml';
import markdownLang from 'highlight.js/lib/languages/markdown';
import go from 'highlight.js/lib/languages/go';
import rust from 'highlight.js/lib/languages/rust';
import c from 'highlight.js/lib/languages/c';
import cpp from 'highlight.js/lib/languages/cpp';
import csharp from 'highlight.js/lib/languages/csharp';
import plaintext from 'highlight.js/lib/languages/plaintext';

hljs.registerLanguage('javascript', javascript);
hljs.registerLanguage('js', javascript);
hljs.registerLanguage('jsx', javascript);
hljs.registerLanguage('typescript', typescript);
hljs.registerLanguage('ts', typescript);
hljs.registerLanguage('python', python);
hljs.registerLanguage('py', python);
hljs.registerLanguage('java', java);
hljs.registerLanguage('xml', xml);
hljs.registerLanguage('html', xml);
hljs.registerLanguage('vue', xml);
hljs.registerLanguage('css', css);
hljs.registerLanguage('json', json);
hljs.registerLanguage('bash', bash);
hljs.registerLanguage('sh', bash);
hljs.registerLanguage('shell', bash);
hljs.registerLanguage('sql', sql);
hljs.registerLanguage('yaml', yaml);
hljs.registerLanguage('yml', yaml);
hljs.registerLanguage('markdown', markdownLang);
hljs.registerLanguage('md', markdownLang);
hljs.registerLanguage('go', go);
hljs.registerLanguage('rust', rust);
hljs.registerLanguage('c', c);
hljs.registerLanguage('cpp', cpp);
hljs.registerLanguage('csharp', csharp);
hljs.registerLanguage('cs', csharp);
hljs.registerLanguage('plaintext', plaintext);
hljs.registerLanguage('text', plaintext);
hljs.registerLanguage('txt', plaintext);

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
      
      // Base64 编码源码,供复制/预览按钮读取(避免破坏 HTML 属性)
      const b64Code = typeof window !== 'undefined' ? btoa(unescape(encodeURIComponent(token.text))) : '';

      // macOS style header(右侧:语言名 + 复制按钮)
      const headerHtml = `
        <div class="code-block-header">
          <div class="mac-dots">
            <span class="dot red"></span>
            <span class="dot yellow"></span>
            <span class="dot green"></span>
          </div>
          <div class="code-header-right">
            <div class="code-lang">${lang || 'text'}</div>
            <button class="code-copy-btn" data-code="${b64Code}" title="复制代码" aria-label="复制代码">
              <svg xmlns="http://www.w3.org/2000/svg" width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"></rect><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"></path></svg>
            </button>
          </div>
        </div>
      `;

      // Inject Preview button for HTML-like languages
      if (lang === 'html' || lang === 'vue' || lang === 'react') {
        html = `<div class="code-block-wrapper has-preview">
                  ${headerHtml}
                  <div class="code-block-body">
                    ${html}
                  </div>
                  <div class="preview-action-bar">
                    <button class="preview-html-btn" data-code="${b64Code}">
                      <svg xmlns="http://www.w3.org/2000/svg" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" style="margin-right: 4px;"><polygon points="5 3 19 12 5 21 5 3"></polygon></svg>
                      运行并预览页面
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