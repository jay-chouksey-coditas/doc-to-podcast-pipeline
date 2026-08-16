# Doc-to-Podcast Pipeline

Turns a real document into a short narrated explainer: RAG over the document,
an agent that plans the script in steps and expands each section from
retrieved context, a critic/reflection pass that catches claims the source
doesn't support, text-to-speech narration, and an MCP tool call that saves
the transcript and audio side by side.

This is Option 3 (Doc-to-podcast pipeline) from the GenAI assignment
(`docs/GenAI Assignments.pdf`). See `docs/superpowers/specs/2026-08-16-doc-to-podcast-design.md`
for the full design and `docs/design-note.md` for the ~300-word design note.

## Architecture

**Pattern: plan-and-execute with reflection/critic** (Session 5). Why: see
`docs/design-note.md`.

```
document -> chunk -> embed -> vector store (RAG, Session 3)
                                    |
                              PlannerAgent -> outline (Session 2: structured JSON, few-shot)
                                    |
                  for each section: retrieve top-k -> SectionExpanderAgent
                                    |                  (grounded generation)
                              CriticAgent (reflection) -> flags unsupported claims
                                    |                      -> revise flagged sections (capped rounds)
                              final transcript
                                    |
                              OpenAI TTS -> audio.mp3
                                    |
                  ActionAgent (Thought/Action/Observation, tool_call_id,
                  MAX_ITERATIONS) -> MCP client -> MCP server (separate
                  process, stdio, Session 6) -> writes transcript.txt +
                  audio.mp3 side by side
```

Every stage's latency and every LLM call's token usage is recorded in the
response and in `output/<runId>/run-log.json` (Session 1/7 cost & latency
awareness): `chunk_ms, embed_ms, plan_llm_ms, expand_llm_ms, critic_llm_ms,
tts_ms, mcp_ms, totalMs`, plus `promptTokens`, `completionTokens`,
`embeddingTokens`.

## Requirements

- Java 25 (the project targets `java.version=25` in `pom.xml`)
- Maven (the included `mvnw`/`mvnw.cmd` wrapper works without a system install)
- An OpenAI API key with access to a chat model, an embeddings model, and TTS

## Setup

1. Set your API key as an environment variable — **never commit it**:

   ```bash
   # macOS/Linux
   export OPENAI_API_KEY=sk-REPLACE_ME

   # Windows PowerShell
   $env:OPENAI_API_KEY = "sk-REPLACE_ME"
   ```

   `OPENAI_API_KEY` is read from the environment only (`application.properties`
   references `${OPENAI_API_KEY:}`) — it is a placeholder until you add your
   real key. Optional overrides: `OPENAI_BASE_URL`, `OPENAI_CHAT_MODEL`
   (default `gpt-4o-mini`), `OPENAI_EMBEDDING_MODEL` (default
   `text-embedding-3-small`), `OPENAI_TTS_MODEL` (default `tts-1`),
   `OPENAI_TTS_VOICE` (default `alloy`), `PODCAST_OUTPUT_DIR` (default
   `output`).

2. Build and run:

   ```bash
   ./mvnw spring-boot:run
   ```

   (Windows: `mvnw.cmd spring-boot:run`)

   The app starts on `http://localhost:8080`.

## Run it

```bash
curl -X POST http://localhost:8080/api/podcast/generate \
  -H "Content-Type: application/json" \
  -d '{
        "documentPath": "sample-data/source-doc.md",
        "topic": "why we adopted MCP and how it works",
        "confirmOverwrite": false
      }'
```

The response includes the outline, the final (post-critic) sections, the
full transcript, the critic report, per-stage timings, token counts, and the
Thought/Action/Observation agent trace for the MCP save call. The audio and
transcript land at `output/<runId>/audio.mp3` and
`output/<runId>/transcript.txt`, with `output/<runId>/run-log.json` alongside
them.

Point `documentPath` at any real document you want (a README, a policy doc, a
paper) — it just needs to be readable as plain text/Markdown from disk.

If you re-run against the same `outputDir` and files already exist there,
the MCP tool call requires `"confirmOverwrite": true` in the request; without
it, the response reports `confirmationRequired: true` and nothing is
overwritten (a human-in-the-loop guard on the one irreversible action in
this app).

## Tests

```bash
./mvnw test
```

Unit tests cover the chunker and vector store (deterministic, no network
calls) and the planner/critic JSON parsing against a fake OpenAI client
(`src/test/java/.../agent/FakeOpenAiClient.java`) so agent logic is verified
without hitting the real API. See `eval/eval-cases.md` for the end-to-end
evaluation set (5-10 cases run against `sample-data/source-doc.md`).

## Project layout

```
src/main/java/com/example/gen_ai_assignment/
  config/   OpenAiProperties, PipelineProperties, RestClient bean
  openai/   OpenAiClient interface + REST implementation (chat, embeddings, TTS)
  rag/      DocumentChunker, Embedder, InMemoryVectorStore
  agent/    PlannerAgent, SectionExpanderAgent, CriticAgent, PodcastPipelineOrchestrator
  mcp/      PodcastMcpServer (separate process), PodcastMcpClient, ActionAgent (tool loop)
  logging/  StageTimer, RunLog
  web/      PodcastController + request/response DTOs
sample-data/source-doc.md   real source document used by default
eval/eval-cases.md          evaluation set
docs/design-note.md         ~300-word design note
docs/superpowers/specs/     full design spec
```

## Session-by-session mapping

- **Session 1 (Foundations):** `OPENAI_API_KEY` env var only (`OpenAiProperties`,
  `application.properties`); `ChatMessage` list built and passed explicitly per
  call (no framework-managed history); temperatures chosen per stage
  (`openai.plan-temperature=0.3`, `expand-temperature=0.4`,
  `critic-temperature=0.0` — critic needs consistency, expansion needs a
  little variety, see `application.properties`).
- **Session 2 (Prompting):** JSON-mode structured output on every LLM call
  (`PlannerAgent`, `SectionExpanderAgent`, `CriticAgent`); one-shot example
  embedded in `PlannerAgent`'s system prompt.
- **Session 3 (RAG):** `DocumentChunker` (chunking), `Embedder` (embeddings),
  `InMemoryVectorStore` (top-k cosine retrieval); narration is cited to
  `[chunk-N]` ids carried through `ExpandedSection.sourceChunkIds`.
- **Session 4 (Agents):** `ActionAgent` — Thought/Action/Observation loop,
  `tool_call_id` per call, every call appended to `RunLog.agentTrace`,
  `MAX_ITERATIONS` (`pipeline.max-tool-iterations`).
- **Session 5 (Architectures):** plan-and-execute + reflection/critic,
  named and justified in `docs/design-note.md`.
- **Session 6 (MCP):** `PodcastMcpServer` runs as its own process and speaks
  real JSON-RPC 2.0 over stdio; `PodcastMcpClient` is a genuine MCP client,
  not a hard-coded function call.
- **Session 7 (Audio/Visual):** OpenAI TTS wired into the flow
  (`OpenAiClient.textToSpeech`), `tts_ms` logged per run.
