import { defineConfig } from 'astro/config';

const siteUrl = process.env.SITE_URL || 'https://shahmdmahi27.github.io';
const basePath = process.env.BASE_PATH || '/RougePDF';

export default defineConfig({
  site: siteUrl,
  base: basePath,
  output: 'static',
  trailingSlash: 'always',
});
