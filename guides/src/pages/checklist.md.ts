import type { APIRoute } from "astro";
import { skillMarkdown } from "../markdown";

// Every checklist item as Markdown at /checklist.md.
export const GET: APIRoute = () => skillMarkdown("checklist.md");
