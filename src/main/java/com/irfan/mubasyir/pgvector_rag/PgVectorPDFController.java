package com.irfan.mubasyir.pgvector_rag;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.naming.directory.SearchResult;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@RestController
public class PgVectorPDFController {
    private final ChatModel chatModel;
    private final VectorStore vectorStore;

    public PgVectorPDFController(ChatModel chatModel, VectorStore vectorStore) {
        this.chatModel = chatModel;
        this.vectorStore = vectorStore;
    }

    @GetMapping("/")
    public String simplify(@RequestParam(value = "question",
                                         defaultValue = "List All Chapter in the Springboot Reference Documentation")
                                         String question) {

        String prompt = """
                Your task is to answer the questions about Springboot Reference Documentation. Use the information from 
                the DOCUMENTS section to provide accurate answers. If unsure or if answer is not found in the 
                DOCUMENTS section, simply state that you don't know the answer.
                
                QUESTION:
                {input)
                
                DOCUMENTS:
                {documents}

                """;


        PromptTemplate template = new PromptTemplate(prompt);
        Map<String, Object> promptsParams = new HashMap<>();
        promptsParams.put("input", question);
        promptsParams.put("documents", findSimiliarData(question));

        return chatModel.call(template.create(promptsParams)).getResult().getOutput().getText();

    }

    private String findSimiliarData(String question) {
        List<Document> documents = vectorStore.similaritySearch(SearchRequest.builder()
                                                                  .query(question)
                                                                  .topK(7) // TWEAK THIS!!
                                                                  .build());
        return documents
                .stream()
                .map(document -> document.getFormattedContent())
                .collect(Collectors.joining());
    }
}
