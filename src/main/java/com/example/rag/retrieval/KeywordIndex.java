package com.example.rag.retrieval;

import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.en.EnglishAnalyzer;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.StringField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.StoredFields;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.similarities.BM25Similarity;
import org.apache.lucene.store.ByteBuffersDirectory;
import org.apache.lucene.store.Directory;
import org.apache.lucene.util.QueryBuilder;
import org.springframework.ai.document.Document;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class KeywordIndex {

    private static final String ID = "id";
    private static final String TEXT = "text";

    private final Analyzer analyzer = new EnglishAnalyzer();
    private final Directory directory = new ByteBuffersDirectory();
    private final Map<String, Document> docsById = new HashMap<>();
    private IndexSearcher searcher;

    void add(List<Document> documents) {
        IndexWriterConfig config = new IndexWriterConfig(analyzer).setSimilarity(new BM25Similarity());
        try (IndexWriter writer = new IndexWriter(directory, config)) {
            for (Document doc : documents) {
                org.apache.lucene.document.Document entry = new org.apache.lucene.document.Document();
                entry.add(new StringField(ID, doc.getId(), Field.Store.YES));
                entry.add(new TextField(TEXT, doc.getText(), Field.Store.NO));
                writer.addDocument(entry);
                docsById.put(doc.getId(), doc);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        searcher = openSearcher();
    }

    List<Document> search(String query, int limit) {
        Query parsed = new QueryBuilder(analyzer).createBooleanQuery(TEXT, query);
        if (parsed == null || searcher == null) {
            return List.of();
        }
        try {
            StoredFields stored = searcher.storedFields();
            List<Document> results = new ArrayList<>();
            for (ScoreDoc hit : searcher.search(parsed, limit).scoreDocs) {
                results.add(docsById.get(stored.document(hit.doc).get(ID)));
            }
            return results;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private IndexSearcher openSearcher() {
        try {
            IndexSearcher opened = new IndexSearcher(DirectoryReader.open(directory));
            opened.setSimilarity(new BM25Similarity());
            return opened;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
