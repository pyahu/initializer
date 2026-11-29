# The generator page

Read the root `AGENTS.md` first: its rules hold here too. This is the page of https://start.pyahu.io, the Next.js
frontend a generated project gets (`templates/nextjs/`) with the generator's form in place of the sample. It calls
the API in `services/start/src/main/openapi/start.yaml`.

```sh
npm run api          # regenerate src/api/schema.d.ts after a change to start.yaml
npm run api:check    # fail when schema.d.ts is out of date
npm run build
npm run test:e2e     # the form in a browser (e2e/)
```

A change here needs the `start-web` image redeployed.

`next dev` keeps the block below in sync with the installed Next.js. Leave it in place and commit it when it changes.

<!-- BEGIN:nextjs-agent-rules -->

## This is NOT the Next.js you know

This version has breaking changes — APIs, conventions, and file structure may all differ from your training data. Read the relevant guide in `node_modules/next/dist/docs/` (resolved from this file's directory; in monorepos the `next` package may not be visible from the repo root) before writing any code. Heed deprecation notices.

This block is written and re-added by `next dev` — verify at `node_modules/next/dist/server/lib/generate-agent-files.js`. Removing it from a diff only re-creates the uncommitted change; committing it with your work keeps the tree clean.

<!-- END:nextjs-agent-rules -->
