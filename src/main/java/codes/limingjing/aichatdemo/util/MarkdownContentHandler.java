package codes.limingjing.aichatdemo.util;

import org.xml.sax.Attributes;
import org.xml.sax.helpers.DefaultHandler;

/**
 * 自定义 Tika SAX 处理器，将 Tika 解析出的 XHTML 事件流实时转换为带层级的 Markdown 文本。
 * 从而在提取复杂文档（如 PDF, Word）时，保留标题、段落和列表等结构信息，
 * 有利于后续的分块（Chunking）和向量检索。
 */
public class MarkdownContentHandler extends DefaultHandler {

    private final StringBuilder md = new StringBuilder();
    
    // 标记当前是否处于特定的块级元素内
    private boolean inParagraph = false;
    private boolean inHeader = false;
    private boolean inList = false;
    private boolean inListItem = false;
    
    // 用于处理超链接等
    private boolean inAnchor = false;
    private String href = "";

    @Override
    public void startElement(String uri, String localName, String qName, Attributes attributes) {
        String name = localName != null && !localName.isEmpty() ? localName.toLowerCase() : qName.toLowerCase();
        
        switch (name) {
            case "h1":
                md.append("# ");
                inHeader = true;
                break;
            case "h2":
                md.append("## ");
                inHeader = true;
                break;
            case "h3":
                md.append("### ");
                inHeader = true;
                break;
            case "h4":
                md.append("#### ");
                inHeader = true;
                break;
            case "h5":
                md.append("##### ");
                inHeader = true;
                break;
            case "h6":
                md.append("###### ");
                inHeader = true;
                break;
            case "p":
            case "div":
                inParagraph = true;
                break;
            case "ul":
            case "ol":
                inList = true;
                break;
            case "li":
                md.append("- ");
                inListItem = true;
                break;
            case "b":
            case "strong":
                md.append("**");
                break;
            case "i":
            case "em":
                md.append("*");
                break;
            case "a":
                inAnchor = true;
                href = attributes.getValue("href");
                if (href != null) {
                    md.append("[");
                }
                break;
        }
    }

    @Override
    public void endElement(String uri, String localName, String qName) {
        String name = localName != null && !localName.isEmpty() ? localName.toLowerCase() : qName.toLowerCase();
        
        switch (name) {
            case "h1":
            case "h2":
            case "h3":
            case "h4":
            case "h5":
            case "h6":
                md.append("\n\n");
                inHeader = false;
                break;
            case "p":
            case "div":
                md.append("\n\n");
                inParagraph = false;
                break;
            case "ul":
            case "ol":
                md.append("\n");
                inList = false;
                break;
            case "li":
                md.append("\n");
                inListItem = false;
                break;
            case "b":
            case "strong":
                md.append("**");
                break;
            case "i":
            case "em":
                md.append("*");
                break;
            case "a":
                if (href != null) {
                    md.append("](").append(href).append(")");
                }
                inAnchor = false;
                href = "";
                break;
        }
    }

    @Override
    public void characters(char[] ch, int start, int length) {
        String text = new String(ch, start, length);
        
        // 简单处理，去除非法换行
        if (inHeader || inParagraph || inListItem || inAnchor) {
            text = text.replace('\n', ' ');
        }
        
        md.append(text);
    }

    @Override
    public String toString() {
        // 清理多余的连续换行
        return md.toString().replaceAll("\\n{3,}", "\n\n").trim();
    }
}
