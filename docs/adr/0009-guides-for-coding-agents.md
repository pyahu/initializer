# 9. Generated projects carry the guides of their baseline for coding agents

Date: 2026-11-29. Status: accepted. Owner: Pyahu (Terson Rigaud).

## Context

Teams that adopt Pyahu want their AI coding tools (Claude Code, Codex, GitHub Copilot, Cursor and others) to use
the Pyahu projects and practices where they apply, and not where they do not. The guides already suited tools: an
Agent Skill generated from the same source as the site, checklist IDs, step anchors that stay, and an `AGENTS.md`
in every project. Delivery was the weak part:

- **Tools rarely look for docs on their own.** A study of 15 tools found none fetched `llms.txt` unprompted
  (arXiv 2610.38361, October 2026). Vercel measured, on APIs missing from model training, 53% with no docs, 53% with
  a skill available (the tool did not invoke it in 56% of runs), 79% when told to use the skill and 100% with a docs
  index inside `AGENTS.md` (January 2026). `AGENTS.md` is the file every tool reads.
- **The skill was not in the project.** `AGENTS.md` linked the website and said to copy the skill from GitHub. The
  website follows the newest baseline, so a project a few baselines old read advice for versions it does not have.
- **Nothing told a tool which Pyahu projects the project uses**, so a tool could add a Compose file next to
  `pyahu.yaml` or install a tool the Toolchain already pins.

Ways weighed:

- **An MCP server for the docs.** The docs are static, about 1 MB, versioned by baseline and best read from the
  project; a server adds a service to run and tool definitions to every context, and gives nothing a file does not.
  It becomes worth it with live state to act on, or if measured retrieval failures call for version-aware search.
- **A pinned link instead of a copy.** Links to a release tag are immutable, but a sandboxed tool often has no
  network (Codex's default), and a person reviewing a change cannot see what the tool read.
- **A copy per tool** (`.claude/skills/`, `.codex/skills/` and others) duplicates 740 KB for each tool. One copy in
  `.agents/skills/`, the shared location Codex and GitHub Copilot read, plus a pointer in `AGENTS.md`, reaches every
  tool. A review by a second model agreed on the layered approach, asked that the advice not forbid what the guides
  allow (ADR 0007 keeps Docker Compose for one service) and that agent evaluations follow.

## Decision

- **Every project and every monorepo gets `.agents/skills/pyahu-production-guides/`**, the repository's `skills/`
  folder copied as it is (no template rendering). The generator's build packs it as the `agents` template set.
- **`AGENTS.md` gets a section "Pyahu in this project"**: where the guides of the baseline are and that they win over
  the website; that tools come from the Pyahu Toolchain, local dependencies from `pyahu.yaml` and the Pyahu CLI (or
  `compose.yml`), and routine commands from `mise.toml`; and that decisions against a checklist item are written in
  `CHECKLIST.md`. It asks the tool to follow the guide step behind each change and to say so when a guide's
  "When this is not for you" fits better. It never forbids what a guide allows.
- **The skill is a file a person owns**: `.agents/skills/` joins "Leave these to a person", and upgrading to a newer
  baseline replaces the folder with the one of the new baseline's tag.
- **No MCP server** for the guides.

## Consequences

- A tool reads advice that matches the project's versions, offline, and a reviewer sees in the repository what it
  read. A generated project grows by about 740 KB of Markdown.
- A change to a guide's text reaches new projects once the `start` image is redeployed, as a template change does.
- `MonorepoFixtureTest` leaves `.agents/skills/` out, since `guidekit generate --check` already keeps `skills/`
  current; `GenerationTest` checks that every project carries the skill byte for byte; `drift.yaml` omits it from the
  generator's own repository, whose `skills/` is the source.
- The sites publish each guide as Markdown (`/guides/<slug>.md`, named by a `rel="alternate"` link) and
  `llms.txt` links those copies, for tools outside a generated project. https://pyahu.io/llms.txt maps every
  Pyahu Community project.
- `go run ./cmd/agenteval` runs coding agents on generated projects with and without the section, and two model
  judges rate each change against checklist items ([evals/agents](../../evals/agents/README.md)). The first,
  exploratory results and their limits are on the AI coding agents page. Cases where Pyahu does not fit (an
  unrelated stack, a team exception) come before any installer or plugin.
