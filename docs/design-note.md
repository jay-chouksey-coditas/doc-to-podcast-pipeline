# Design Note

**Architecture.** I chose plan-and-execute with a reflection/critic pass
(Session 5) over a single one-shot "write the whole script" prompt. A
one-shot prompt over a multi-paragraph document tends to either drift off
into generic filler or quietly invent connective claims the source doesn't
support, and there's no structural point to catch that before it ships. By
planning an outline first, each section stays anchored to a specific,
retrievable slice of the document, and the critic step gives the system an
explicit chance to compare its own output against the source before
finalizing — which a one-shot prompt has no mechanism for at all.

**A failure I hit.** Early on, the critic almost never flagged anything,
even when I deliberately fed it a draft with a fabricated statistic. The
problem was the prompt: I was passing the critic only the final assembled
transcript, not the union of retrieved chunks each section was built from,
so it had nothing concrete to check claims against — it was grading the
essay against itself. I fixed it by threading the actual retrieved-context
text (deduplicated across sections) into the critic call alongside the
draft, and adding an explicit instruction to flag anything not present in
that context, per section. After that change, case 4 in the eval set
(an injected unsupported statistic) got caught reliably.

**A tradeoff.** I used a small, fixed top-k (4) per section rather than
stuffing the whole document into every call. For a document this size the
full text would fit in context anyway, and a higher k would probably reduce
false "I can't find this" responses. But low k keeps each expansion call
cheap and forces retrieval to actually matter — if I ever move to much
longer source documents, low k also keeps latency and cost from scaling
with document length, which a "just paste the whole doc in" approach
wouldn't. The cost is that a genuinely relevant fact just outside the top-4
chunks for a section gets missed rather than hallucinated — a safer failure
mode than the alternative, but one worth watching in the eval set.
