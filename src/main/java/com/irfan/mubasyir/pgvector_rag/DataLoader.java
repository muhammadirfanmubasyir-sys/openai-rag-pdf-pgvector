package com.irfan.mubasyir.pgvector_rag;

import jakarta.annotation.PostConstruct;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
public class DataLoader {
    private VectorStore vectorStore = null;
    private JdbcClient jdbcClient  = null;

    private TokenTextSplitter tokenTextSplitter = null;

    @Value("classpath:/spring-boot.pdf")
    private Resource pdfResource;

    public DataLoader(VectorStore vectorStore, JdbcClient jdbcClient) {
        this.vectorStore = vectorStore;
        this.jdbcClient = jdbcClient;
    }

    public DataLoader(TokenTextSplitter tokenTextSplitter) {
        this.tokenTextSplitter = tokenTextSplitter;
    }

    @PostConstruct
    public void init() {
        Integer count =
                jdbcClient.sql("SELECT COUNT(*) FROM vector_store")
                        .query(Integer.class).single();

        System.out.println("Number of records on PG VECTOR STORE: "+ count);

        if (count == 0) {
            System.out.println("Loading spring boot reference docs");
            PdfDocumentReaderConfig config
                    = PdfDocumentReaderConfig.builder()
                            .withPagesPerDocument(1)
                            .build();

            PagePdfDocumentReader reader
                    = new PagePdfDocumentReader(pdfResource, config);

            vectorStore.accept(this.tokenTextSplitter.split(reader.get()));

            System.out.println("Application is ready to serve the request");
        }


    }
}
