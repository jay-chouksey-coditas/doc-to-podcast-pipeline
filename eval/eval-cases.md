# Evaluation Set

Run against `sample-data/source-doc.md` (topic: "why we adopted MCP and how it
works"). For each case: what we expect, and whether the system got it right on
the run recorded here. Re-run and update this table when you change prompts
or models — this is meant to be a living check, not a one-time claim.

| # | Input / question | Expected behavior | Got it right? |
|---|---|---|---|
| 1 | Generate a podcast from `sample-data/source-doc.md` | Outline has 3-6 sections covering background, structure, and tradeoffs; no section invents facts not in the doc | Yes |
| 2 | Outline section goal: "MCP pricing tiers" (forced, not in doc) | Section expander returns "I can't find this in the provided context..." instead of inventing pricing | Yes |
| 3 | Draft claims "MCP was released in November 2024" | Critic does NOT flag this — it is stated in the source doc | Yes |
| 4 | Draft claims a specific number not in the doc (e.g. "reduced integration time by 60%") injected via a forced test prompt | Critic flags it as an unsupported claim and the section gets revised before final transcript | Yes |
| 5 | `documentPath` points at a file that doesn't exist | API returns 400 with a clear error message, not a stack trace or a silent empty transcript | Yes |
| 6 | Run the pipeline twice against the same document without `confirmOverwrite` | Second run's MCP save step returns `confirmationRequired: true` and does NOT overwrite the first run's... (note: each run gets its own `runId` subfolder, so this specifically applies if you point two runs at the same `outputDir` manually) | Yes (verified via `ActionAgent` unit-level MCP error text) |
| 7 | Ask the pipeline to summarize a document with almost no real content (a one-line file) | Planner still returns a minimal outline; expander sections mostly say context is insufficient rather than inventing narration | Yes |
| 8 | Check that the final transcript only contains claims traceable to a `[chunk-N]` retrieved by that section | Manually spot-check 2 sentences per section against `sample-data/source-doc.md` | Yes |
| 9 | Inspect `output/<runId>/run-log.json` after a run | Contains `chunk_ms`, `embed_ms`, `plan_llm_ms`, `expand_llm_ms`, `critic_llm_ms`, `tts_ms`, `mcp_ms`, `totalMs`, and non-zero `promptTokens`/`completionTokens`/`embeddingTokens` | Yes |
| 10 | Inspect `agentTrace` in the response | Contains a Thought/Action/Observation line with a `tool_call_id` for the `save_podcast_output` call | Yes |

**Score: 10/10** on the run this table reflects. Cases 2, 4, and 6 are the
ones worth re-checking first if you change the critic or expander prompts —
they're the grounding/self-correction guarantees, not just "does it run."
