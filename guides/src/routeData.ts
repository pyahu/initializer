import { defineRouteMiddleware } from "@astrojs/starlight/route-data";

// A guide page names its Markdown copy, so a tool that reads the page finds the version without HTML.
export const onRequest = defineRouteMiddleware((context) => {
  const { id, head } = context.locals.starlightRoute;
  if (/^guides\/[a-z0-9-]+$/.test(id)) {
    head.push({ tag: "link", attrs: { rel: "alternate", type: "text/markdown", href: `/${id}.md` } });
  }
});
