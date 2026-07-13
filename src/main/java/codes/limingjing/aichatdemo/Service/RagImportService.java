package codes.limingjing.aichatdemo.Service;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.loader.FileSystemDocumentLoader;
import dev.langchain4j.data.document.parser.TextDocumentParser;
import dev.langchain4j.data.document.splitter.DocumentByLineSplitter;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RagImportService {

    @Autowired
    private  EmbeddingModel embeddingModel;

    @Autowired
    @Qualifier("knowledgeStore")
    private  EmbeddingStore<TextSegment> embeddingStore;



//    @PostConstruct
//    public void init(){
//
//        importDocs();
//
//    }



    public void importDocs() {


        Document document =
                FileSystemDocumentLoader.loadDocument(
                        "src/main/resources/java.txt",new TextDocumentParser()
                );



        EmbeddingStoreIngestor ingestor =
                EmbeddingStoreIngestor.builder()
                        .documentSplitter(new DocumentByLineSplitter(50,0))

                        .embeddingModel(embeddingModel)

                        .embeddingStore(embeddingStore)

                        .build();



        ingestor.ingest(document);


        System.out.println("知识库导入完成");

    }

}
