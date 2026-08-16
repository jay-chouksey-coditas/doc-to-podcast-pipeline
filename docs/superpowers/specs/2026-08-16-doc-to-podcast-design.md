# Doc-to-Podcast Pipeline — Design Spec

Date: 2026-08-16
Assignment: GenAI Assignments — Option 3 (Doc-to-podcast pipeline)

## Goal

Take a real document, run RAG over it, plan a narration script (plan-and-execute),
self-critique it against the source (reflection), narrate it with TTS, and save the
audio + transcript locally via a real MCP tool call. Java/Spring Boot implementation.

## Architecture pattern

**Plan-and-Execute with Reflection/Critic** (Session 5). Chosen over a single one-shot
prompt because it lets the agent structure long-form output (outline first, expand
each section) and self-correct against the source before finalizing — the assignment
explicitly asks for planning + self-correction, which a one-shot generation cannot do.

## Package layout (`com.example.gen_ai_assignment`)

- `config` — `OpenAiProperties` (env-var-backed api key/model names), `RestClient` bean,
  `PipelineProperties` (chunk size/overlap, top-k, max iterations, max revision rounds)
- `openai` — `OpenAiClient`: wraps Chat Completions, Embeddings, and TTS (`/v1/audio/speech`)
  REST calls. Every call returns latency + prompt/completion token counts alongside the
  payload. Interface-based so tests can substitute a fake.
- `rag` — `DocumentChunker` (fixed-size, overlapping, sentence-aware where possible),
  `Embedder` (wraps `OpenAiClient` embeddings), `InMemoryVectorStore` (cosine similarity,
  top-k retrieval, per-run — rebuilt fresh for each document)
- `agent` —
  - `PlannerAgent`: one JSON-mode LLM call → ordered outline `[{section, goal}]`.
    One few-shot example embedded in the system prompt.
  - `SectionExpanderAgent`: per outline section, retrieves top-k chunks, expands into
    narration text grounded ONLY in retrieved context (system prompt forces
    "I can't find this in the provided context" over invention).
  - `CriticAgent`: reviews the assembled draft against the full retrieved context,
    returns JSON `{unsupportedClaims: [...], needsRevision: bool}`. If flagged,
    `SectionExpanderAgent` revises just the flagged sections. Capped at
    `pipeline.max-revision-rounds` (default 2).
  - `PodcastPipelineOrchestrator`: wires chunk → embed → plan → expand → critique/revise
    → TTS → MCP save, and assembles the `RunLog`.
- `mcp` —
  - `PodcastMcpServer`: standalone Java process (own `main`), built on the official MCP
    Java SDK (`io.modelcontextprotocol.sdk:mcp`) over stdio transport. Exposes one tool,
    `save_podcast_output(transcript, audioBase64, outputDir, confirmOverwrite)`, which
    writes `transcript.txt` and `audio.mp3` side by side.
  - `PodcastMcpClient`: launches the server as a subprocess, connects over stdio,
    exposes a `callSaveTool(...)` method to the orchestrator.
  - `ActionAgent`: the Thought/Action/Observation tool-calling loop around the MCP
    client call — logs each iteration, carries a `tool_call_id`, enforces
    `MAX_ITERATIONS` (default 3: normally resolves in 1). If the output directory
    already contains files from a prior run and `confirmOverwrite` was not set on the
    request, the Observation is a "confirmation required" message and the loop stops
    without writing — a simple human-in-the-loop gate on the one irreversible action.
- `web` — `PodcastController` (`POST /api/podcast/generate`), request/response DTOs.
- `logging` — `StageTimer` + `RunLog`: records `chunk_ms, embed_ms, plan_llm_ms,
  expand_llm_ms, critic_llm_ms, tts_ms, mcp_ms, total_ms` and cumulative
  prompt/completion token counts; returned in the response and written to
  `output/<runId>/run-log.json`.

## Request/response

`POST /api/podcast/generate`
```json
{ "documentPath": "sample-data/source-doc.md", "topic": "optional focus hint", "confirmOverwrite": false }
```

Response: transcript (final script), per-section outline, critic report, output file
paths, timings, token counts.

## Grounded generation

Every LLM call that touches document content (expand, critic) has a system prompt that
constrains it to the retrieved context block and instructs it to say
"I can't find this in the provided context" instead of inventing an answer. The critic
step is the enforcement mechanism: it explicitly checks the draft against context and
flags claims the context doesn't support.

## Safety on actions

The only write/action is the MCP save call. It goes through a real tool call (not a
hard-coded file write), is logged with Thought/Action/Observation + `tool_call_id`, and
is capped by `MAX_ITERATIONS`. Overwriting an existing run's output requires
`confirmOverwrite=true` in the request (HITL gate).

## Testing / evaluation

- Unit tests for `DocumentChunker` and `InMemoryVectorStore` — deterministic, no API calls.
- `OpenAiClient` is an interface; tests use a fake implementation with canned responses.
- `eval/eval-cases.md` (or `.json`): 5–10 canned inputs (document + expected behavior,
  e.g. "critic should flag claim X not in doc") with a note on pass/fail — this is the
  assignment's required evaluation set.

## Config / secrets

`OPENAI_API_KEY` read from env var only, never committed (`.gitignore` already present).
`application.properties` references `${OPENAI_API_KEY}` and default model names
(`gpt-4o-mini`, `text-embedding-3-small`, `tts-1`), each overridable via env vars.

## Sample data

`sample-data/source-doc.md` — a real, non-trivial README-style document included in the
repo so the app runs out of the box before the user swaps in their own document later.
