package codes.limingjing.aichatdemo.functioncall;

import com.vladsch.flexmark.docx.converter.DocxRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.ast.Node;
import com.vladsch.flexmark.util.data.MutableDataSet;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import lombok.extern.slf4j.Slf4j;
import org.docx4j.openpackaging.packages.WordprocessingMLPackage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.File;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * 文档生成类工具:把 Markdown 渲染成排好版的 Word 文档。
 */
@Slf4j
@Component("documentTools")
public class DocumentTools {

    @Value("${static.files-dir}")
    private String filesDir;

    @Tool("生成并排版 Word 文档（.docx），返回前端 UI 渲染标签。" +
          "何时调用：用户要求生成报告、检讨书、文章、文档等可下载文件时。" +
          "何时不调用：(1) 用户只是要你在对话里直接回答或展示文本（如代码块、Markdown 段落）；(2) 用户要的是 PDF 或其他格式。" +
          "参数要求：title 不要带 .docx 后缀；markdownContent 必须是标准 Markdown（含 # 标题、**加粗**、列表等），不要用 HTML。" +
          "返回：成功返回形如 [UI:Word:标题|下载链接] 的标签，你必须在回复中原样输出此标签（含中括号）；失败返回 'Word 文档生成失败：...'。" +
          "失败处理：将失败原因告知用户，不要编造下载链接。")
    public String generateWordDocument(
            @P("文档的标题（作为文件名，不需要包含 .docx 后缀）") String title,
            @P("文档的完整正文内容（必须使用标准 Markdown 格式，包含 # 标题、加粗、列表等，以获得最佳排版效果）") String markdownContent) {
        try {
            // 1. 设置 Flexmark 解析器
            MutableDataSet options = new MutableDataSet();
            Parser parser = Parser.builder(options).build();
            Node document = parser.parse(markdownContent);

            // 2. 初始化 Word 模板 (docx4j)
            WordprocessingMLPackage template = DocxRenderer.getDefaultTemplate();
            DocxRenderer renderer = DocxRenderer.builder(options).build();

            // 3. 将 Markdown AST 渲染到 Word 中
            renderer.render(document, template);

            // 4. 保存文件到静态资源目录
            String fileName = UUID.randomUUID().toString().substring(0, 8) + "_" + title + ".docx";
            File outDir = new File(filesDir);
            if (!outDir.exists()) {
                outDir.mkdirs();
            }
            File outFile = new File(outDir, fileName);
            template.save(outFile);

            // 5. 返回 UI 渲染标签
            String fileUrl = "/files/" + URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
            return String.format("请严格在回复中输出此标签（包含中括号）：[UI:Word:%s.docx|%s]", title, fileUrl);

        } catch (Exception e) {
            log.error("生成 Word 文档失败", e);
            return "Word 文档生成失败：" + e.getMessage();
        }
    }
}
