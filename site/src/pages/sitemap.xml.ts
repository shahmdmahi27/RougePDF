import type { APIRoute } from 'astro';
import { TOOLS } from '../data/tools';

export const GET: APIRoute = ({ site }) => {
  const origin = (site?.toString() || 'https://shahmdmahi27.github.io').replace(/\/$/, '');
  const base = import.meta.env.BASE_URL.endsWith('/')
    ? import.meta.env.BASE_URL
    : `${import.meta.env.BASE_URL}/`;

  const paths = [
    base,
    `${base}bn/`,
    `${base}privacy/`,
    `${base}terms/`,
    `${base}support/`,
    `${base}contact/`,
    ...TOOLS.flatMap((t) => [`${base}tools/${t.slug}/`, `${base}bn/tools/${t.slug}/`]),
  ];

  const urls = paths.map((p) => `  <url><loc>${origin}${p}</loc></url>`).join('\n');
  const xml = `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n${urls}\n</urlset>\n`;
  return new Response(xml, {
    headers: { 'Content-Type': 'application/xml; charset=utf-8' },
  });
};
