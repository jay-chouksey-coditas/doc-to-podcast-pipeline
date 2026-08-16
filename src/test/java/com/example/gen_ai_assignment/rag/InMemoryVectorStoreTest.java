package com.example.gen_ai_assignment.rag;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InMemoryVectorStoreTest {

    @Test
    void topKReturnsMostSimilarFirst() {
        InMemoryVectorStore store = new InMemoryVectorStore();
        store.add(new Chunk("a", "billing text"), new double[]{1, 0, 0});
        store.add(new Chunk("b", "delivery text"), new double[]{0, 1, 0});
        store.add(new Chunk("c", "billing related text"), new double[]{0.9, 0.1, 0});

        List<ScoredChunk> top = store.topK(new double[]{1, 0, 0}, 2);

        assertEquals(2, top.size());
        assertEquals("a", top.get(0).chunk().id());
        assertEquals("c", top.get(1).chunk().id());
    }

    @Test
    void cosineSimilarityIsOneForIdenticalVectors() {
        assertEquals(1.0, InMemoryVectorStore.cosineSimilarity(new double[]{1, 2, 3}, new double[]{1, 2, 3}), 1e-9);
    }

    @Test
    void cosineSimilarityIsZeroForOrthogonalVectors() {
        assertEquals(0.0, InMemoryVectorStore.cosineSimilarity(new double[]{1, 0}, new double[]{0, 1}), 1e-9);
    }
}
