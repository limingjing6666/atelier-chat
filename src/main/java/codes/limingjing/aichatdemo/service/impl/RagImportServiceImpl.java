package codes.limingjing.aichatdemo.service.impl;

import codes.limingjing.aichatdemo.Common.BaseContext;
import codes.limingjing.aichatdemo.service.RagImportService;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.parser.TextDocumentParser;
import dev.langchain4j.data.document.splitter.DocumentByLineSplitter;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class RagImportServiceImpl implements RagImportService {

    @Autowired
    private  EmbeddingModel embeddingModel;

    @Autowired
    @Qualifier("knowledgeStore")
    private  EmbeddingStore<TextSegment> embeddingStore;

    @Value("${doc-processing.chunk.rag-import-size}")
    private int ragImportChunkSize;
    @Value("${doc-processing.chunk.rag-import-overlap}")
    private int ragImportChunkOverlap;


    @Override
    public void importDocs(MultipartFile file) throws IOException {

        String currentUserName = currentUsernameOrThrow();


        //将上传的临时文件转换成输入流
        InputStream inputStream = file.getInputStream();

        //通过langchain4j提供的文档解析器解析
        Document document = new TextDocumentParser().parse(inputStream);

        //给document设置meta数据标签

        document.metadata().put("userName", currentUserName);
        document.metadata().put("fileName", file.getOriginalFilename());
        document.metadata().put("uploadTime", LocalDateTime.now().toString());


        EmbeddingStoreIngestor ingestor =
                EmbeddingStoreIngestor.builder()
                        .documentSplitter(new DocumentByLineSplitter(ragImportChunkSize, ragImportChunkOverlap))

                        .embeddingModel(embeddingModel)

                        .embeddingStore(embeddingStore)

                        .build();

        ingestor.ingest(document);

    }


    private String currentUsernameOrThrow() {
        String username = BaseContext.getCurrentUserName();
        if (username == null || username.isBlank()) {
            throw new IllegalStateException("未登录或会话已失效");
        }
        return username;
    }

}
