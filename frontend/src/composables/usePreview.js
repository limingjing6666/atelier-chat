/**
 * usePreview. 右侧文档/Artifact 预览面板的状态管理。
 *
 * 支持两种预览:
 *   - word: 传文件 URL,由 DocxPreview 渲染
 *   - html: 传 HTML 源码字符串,由 HtmlPreview (iframe srcdoc) 渲染
 *
 * CLOSE_TRANSITION_MS 与 ChatView 中 .preview-sidebar 的 CSS 过渡时长保持一致,
 * 关闭时等动画结束再清空内容,避免面板收起过程中内容突然消失。
 */
import { ref } from 'vue';

export const CLOSE_TRANSITION_MS = 300;

export function usePreview() {
  const isPreviewOpen = ref(false);
  const previewType = ref(null); // 'word' | 'html'
  const previewUrl = ref(null);
  const previewHtmlContent = ref(null);

  let closeTimer = null;

  function handlePreview(payload) {
    // 打开新预览时,取消上一次关闭的延迟清空
    if (closeTimer !== null) {
      clearTimeout(closeTimer);
      closeTimer = null;
    }
    if (typeof payload === 'string') {
      // 兼容原先传 URL 的 Word 预览
      previewType.value = 'word';
      previewUrl.value = payload;
    } else if (payload && payload.type === 'html') {
      previewType.value = 'html';
      previewHtmlContent.value = payload.content;
    }
    isPreviewOpen.value = true;
  }

  function closePreview() {
    isPreviewOpen.value = false;
    closeTimer = setTimeout(() => {
      closeTimer = null;
      previewUrl.value = null;
      previewHtmlContent.value = null;
      previewType.value = null;
    }, CLOSE_TRANSITION_MS); // 等待动画结束
  }

  return {
    isPreviewOpen,
    previewType,
    previewUrl,
    previewHtmlContent,
    handlePreview,
    closePreview
  };
}
