package com.mancio.springai.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.ai.document.Document;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.FileSystemResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

@Service
public class IngestionService {

    private static final Logger logger = LoggerFactory.getLogger(IngestionService.class);
    
    private final VectorStore vectorStore;

    public IngestionService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
        logger.debug("IngestionService created with VectorStore: {}", vectorStore.getClass().getName());
    }

    public int ingest(MultipartFile file) throws IOException {
        String originalFilename = Objects.requireNonNullElse(file.getOriginalFilename(), "document");
        Path tempFile = Files.createTempFile("rag-", "-" + originalFilename);

        logger.debug("Starting ingestion for file: {}", originalFilename);

        try {
            // Scrive il file upload su disco temporaneo
            file.transferTo(tempFile.toFile());
            logger.debug("File uploaded to temporary path: {}", tempFile);

            // 1. READ — Apache Tika legge qualsiasi formato (PDF, DOCX, TXT, HTML, ...)
            logger.debug("Reading document with Tika...");
            TikaDocumentReader reader = new TikaDocumentReader(new FileSystemResource(tempFile.toFile()));
            List<Document> documents = reader.get();
            logger.info("Read {} documents successfully", documents.size());

            // Aggiunge metadato sorgente a ogni documento
            documents.forEach(doc -> doc.getMetadata().put("source", originalFilename));

            // 2. TRANSFORM — Suddivide in chunk (usiamo il splitting interno del VectorStore)
            logger.debug("Splitting {} documents into chunks...", documents.size());
            vectorStore.add(documents);
            
            return documents.size();
        } finally {
            Files.deleteIfExists(tempFile);
            logger.debug("Cleaned up temporary file: {}", tempFile);
        }
    }
}
