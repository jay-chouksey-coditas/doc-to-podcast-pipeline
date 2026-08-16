# Why We Adopted the Model Context Protocol (MCP)

## Background

Our team builds internal AI assistants that need to read from and write to a
growing number of tools: a ticketing system, a calendar, a file store, and a
couple of internal REST APIs. Before this year, every assistant that needed
one of those tools shipped its own hand-written integration. When we added a
new tool, we had to update every assistant that wanted to use it. When a tool's
API changed, every integration broke independently, on its own schedule.

The Model Context Protocol, MCP, is an open protocol originally released by
Anthropic in November 2024 for connecting AI applications to external systems.
It standardizes how an assistant discovers what a tool can do and how it calls
that tool, so the integration work happens once, in the tool, rather than
once per assistant.

## How MCP is structured

MCP defines two roles: a host application (the assistant, or more precisely
the client running inside it) and a server that exposes capabilities. A
single host can connect to many servers at once. Each server can expose three
kinds of capability:

- **Tools** — functions the model can invoke, such as "create a calendar
  event" or "search the ticket backlog." Tools are the closest thing to a
  traditional function call: the client sends arguments, the server runs the
  action, and returns a result.
- **Resources** — read-only data the client can fetch and hand to the model
  as context, like a file's contents or a database record.
- **Prompts** — reusable prompt templates a server can offer, so a client
  doesn't have to hand-author every prompt for a given tool.

Communication happens over JSON-RPC 2.0. Two transports are common: stdio,
where the client launches the server as a local subprocess and talks to it
over standard input and output, and Streamable HTTP, for servers that run
remotely. We use stdio for anything that touches the local filesystem, since
it avoids exposing a network port for something that only needs to run next
to the assistant process.

A typical session starts with an `initialize` handshake, where client and
server exchange protocol versions and capabilities. After that, the client can
call `tools/list` to discover what's available and `tools/call` to invoke a
specific tool by name with a JSON arguments object. The server's response
comes back as a `content` array (text, images, or embedded resources) plus an
`isError` flag, so a failed tool call is still a valid, structured response
rather than a crash.

## What changed for us

We rewrote our file-writing integration — the one that saves generated
reports to a shared drive — as an MCP server with a single tool,
`save_report`. Three different internal assistants now call that same
server instead of three copies of file-writing code. When we needed to add a
confirmation step before overwriting an existing report, we changed it once,
in the server, and every assistant picked up the new behavior automatically.

The other benefit we didn't expect going in: because tool discovery
(`tools/list`) is part of the protocol, a new assistant can point at our
existing MCP servers and immediately see what tools are available, with
descriptions and a JSON schema for the arguments, without us writing any
documentation by hand.

## Tradeoffs we accepted

Running each MCP server as its own process adds startup latency — a few
hundred milliseconds to spawn and complete the `initialize` handshake — and
it's one more process to monitor. For low-frequency actions like saving a
report or filing a ticket, that overhead is negligible. We would not use a
subprocess-per-call for something called on every keystroke.

We also had to decide how much to trust a server's tool descriptions, since
the model plans its actions partly based on that text. We treat any new MCP
server the same way we'd treat a new internal library: it goes through a
short review before an assistant is allowed to call it, and every tool call
is logged so we can audit what an assistant actually did versus what it
claimed it would do.
