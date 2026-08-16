package com.example.gen_ai_assignment.rag;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentChunkerTest {

    private final DocumentChunker chunker = new DocumentChunker();

    @Test
    void chunksShortDocumentIntoOnePiece() {
        String doc = "one two three four five";
        List<Chunk> chunks = chunker.chunk(doc, 10, 2);
        assertEquals(1, chunks.size());
        assertEquals(doc, chunks.get(0).text());
    }

    @Test
    void chunksLongDocumentWithOverlap() {
        StringBuilder doc = new StringBuilder();
        for (int i = 0; i < 100; i++) {
            doc.append("word").append(i).append(" ");
        }
        List<Chunk> chunks = chunker.chunk(doc.toString().trim(), 20, 5);

        assertTrue(chunks.size() > 1);
        // Overlap: the tail of one chunk should reappear at the head of the next.
        String[] firstWords = chunks.get(0).text().split("\\s+");
        String[] secondWords = chunks.get(1).text().split("\\s+");
        assertEquals(firstWords[firstWords.length - 1], secondWords[4]);
    }

    @Test
    void emptyDocumentProducesNoChunks() {
        assertEquals(0, chunker.chunk("   ", 10, 2).size());
    }

    @Test
    void rejectsOverlapGreaterOrEqualToChunkSize() {
        assertThrows(IllegalArgumentException.class, () -> chunker.chunk("some text here", 5, 5));
    }
}
