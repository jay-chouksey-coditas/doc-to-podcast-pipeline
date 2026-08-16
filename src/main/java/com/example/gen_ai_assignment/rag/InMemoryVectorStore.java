package com.example.gen_ai_assignment.rag;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A fresh, in-memory vector store per document (Session 3). Small enough
 * corpora (a single document's chunks) don't need an external vector DB;
 * cosine similarity over a linear scan is plenty fast at this scale.
 */
public class InMemoryVectorStore {

    private final List<Chunk> chunks = new ArrayList<>();
    private final List<double[]> vectors = new ArrayList<>();

    public void add(Chunk chunk, double[] vector) {
        chunks.add(chunk);
        vectors.add(vector);
    }

    public int size() {
        return chunks.size();
    }

    public List<ScoredChunk> topK(double[] queryVector, int k) {
        List<ScoredChunk> scored = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            double score = cosineSimilarity(queryVector, vectors.get(i));
            scored.add(new ScoredChunk(chunks.get(i), score));
        }
        scored.sort(Comparator.comparingDouble(ScoredChunk::score).reversed());
        return scored.subList(0, Math.min(k, scored.size()));
    }

    static double cosineSimilarity(double[] a, double[] b) {
        if (a.length != b.length) {
            throw new IllegalArgumentException("Vector dimension mismatch: " + a.length + " vs " + b.length);
        }
        double dot = 0;
        double normA = 0;
        double normB = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        if (normA == 0 || normB == 0) {
            return 0;
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }
}
