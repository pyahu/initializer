import type { APIRoute, GetStaticPaths } from "astro";
import { readdirSync } from "node:fs";
import { resolve } from "node:path";
import { skillDir, skillMarkdown } from "../../markdown";

// Every guide as Markdown at /guides/<slug>.md.
export const getStaticPaths = (() =>
  readdirSync(resolve(skillDir, "guides"))
    .filter((f) => f.endsWith(".md"))
    .map((f) => ({ params: { slug: f.slice(0, -3) } }))) satisfies GetStaticPaths;

export const GET: APIRoute = ({ params }) => skillMarkdown(`guides/${params.slug}.md`);
