package com.example.gen_ai_assignment.rag;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Fixed-size, overlapping chunker (Session 3). Splits on whitespace so chunk
 * boundaries fall between words rather than mid-token.
 */
@Component
public class DocumentChunker {

    public List<Chunk> chunk(String document, int chunkSize, int overlap) {
        if (chunkSize <= 0) {
            throw new IllegalArgumentException("chunkSize must be positive");
        }
        if (overlap < 0 || overlap >= chunkSize) {
            throw new IllegalArgumentException("overlap must be >= 0 and < chunkSize");
        }

        String[] words = document.trim().split("\\s+");
        List<Chunk> chunks = new ArrayList<>();
        if (words.length == 0 || words[0].isEmpty()) {
            return chunks;
        }

        int step = chunkSize - overlap;
        int index = 0;
        int chunkNumber = 0;
        while (index < words.length) {
            int end = Math.min(index + chunkSize, words.length);
            String text = String.join(" ", List.of(words).subList(index, end));
            chunks.add(new Chunk("chunk-" + chunkNumber, text));
            chunkNumber++;
            if (end == words.length) {
                break;
            }
            index += step;
        }
        return chunks;
    }
}
