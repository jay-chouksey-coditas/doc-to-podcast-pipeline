# Doc-to-Podcast Pipeline Implementation Plan

**Goal:** Working Java/Spring Boot app implementing Option 3 (doc-to-podcast) end to end: RAG, plan-and-execute, critic/reflection, TTS, MCP save, tool-calling loop, per-stage timing/tokens.

**Spec:** `docs/superpowers/specs/2026-08-16-doc-to-podcast-design.md`

**Tech stack:** Java 25, Spring Boot 4.1 (webmvc), Jackson, OpenAI REST APIs (chat completions, embeddings, audio/speech) via `RestClient`, MCP Java SDK (`io.modelcontextprotocol.sdk:mcp`) for the save tool over stdio.

## Execution approach

Implemented directly in this session (not subagent-per-task) given the user asked to complete the project outright. Order below is followed sequentially since later pieces depend on earlier ones (config → openai client → rag → agents → mcp → controller → sample data/README/eval).

## Tasks

1. **Dependencies & config** — add MCP SDK dependency to `pom.xml`; `application.properties` with env-var-backed keys/models; `OpenAiProperties`, `PipelineProperties` config classes.
2. **OpenAI client** — `OpenAiClient` interface + `OpenAiRestClient` impl: `chat(messages, jsonMode, temperature)`, `embed(texts)`, `tts(text)`; each returns latency + token usage.
3. **RAG layer** — `DocumentChunker`, `Embedder`, `InMemoryVectorStore` (cosine top-k) + unit tests (no API calls).
4. **Agents** — `PlannerAgent`, `SectionExpanderAgent`, `CriticAgent`, `PodcastPipelineOrchestrator`.
5. **MCP** — `PodcastMcpServer` (separate process, stdio, `save_podcast_output` tool), `PodcastMcpClient` (launches + calls it), `ActionAgent` (Thought/Action/Observation loop, `tool_call_id`, `MAX_ITERATIONS`, HITL overwrite confirmation).
6. **Logging** — `StageTimer`/`RunLog` recording per-stage ms + tokens, written to `output/<runId>/run-log.json`.
7. **Web layer** — `PodcastController` (`POST /api/podcast/generate`), request/response DTOs.
8. **Sample data + eval + README** — `sample-data/source-doc.md`, `eval/eval-cases.md` (5-10 cases), top-level `README.md` with setup/run steps, `docs/design-note.md` (~300 words).

## Testing

- Unit tests for chunker + vector store (deterministic).
- `FakeOpenAiClient` for tests exercising agents without network calls.
- Manual end-to-end run against `sample-data/source-doc.md` once `OPENAI_API_KEY` is set, verified via curl per README.
