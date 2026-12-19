#!/usr/bin/env node
import { readFileSync, writeFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const HERE = dirname(fileURLToPath(import.meta.url));
const SITE_PATH = resolve(HERE, "../../website/index.html");

export function assetNamesForTag(tag) {
  const version = String(tag || "").trim().replace(/^v/, "");
  if (!/^\d+\.\d+\.\d+(?:[-+][0-9A-Za-z.-]+)?$/.test(version)) {
    throw new Error(`Unsupported release tag "${tag}"`);
  }
  return {
    full: `wattsup-${version}-full-universal.apk`,
    lite: `wattsup-${version}-lite-universal.apk`,
  };
}

export function downloadUrlsFromRelease(release) {
  const expected = assetNamesForTag(release.tag_name);
  const assets = Array.isArray(release.assets) ? release.assets : [];
  const urls = {};
  for (const [edition, name] of Object.entries(expected)) {
    const asset = assets.find((candidate) => candidate.name === name);
    if (!asset) {
      throw new Error(`Release ${release.tag_name} is missing asset ${name}`);
    }
    if (asset.state && asset.state !== "uploaded") {
      throw new Error(`Release asset ${name} is not uploaded (state: ${asset.state})`);
    }
    if (!asset.browser_download_url) {
      throw new Error(`Release asset ${name} has no browser download URL`);
    }
    urls[edition] = asset.browser_download_url;
  }
  return urls;
}

export function applyDownloadLinks(html, urls) {
  let nextHtml = html;
  let changed = false;
  const counts = {};
  for (const [edition, url] of Object.entries(urls)) {
    const linkPattern = new RegExp(`<a\\b[^>]*\\bdata-download="${edition}"[^>]*>`, "g");
    let count = 0;
    nextHtml = nextHtml.replace(linkPattern, (tag) => {
      count += 1;
      if (!/\bhref="[^"]*"/.test(tag)) {
        throw new Error(`Download link data-download="${edition}" is missing an href`);
      }
      const updated = tag.replace(/\bhref="[^"]*"/, `href="${url}"`);
      if (updated !== tag) changed = true;
      return updated;
    });
    if (count === 0) {
      throw new Error(`website/index.html has no data-download="${edition}" link`);
    }
    counts[edition] = count;
  }
  return { html: nextHtml, changed, counts };
}

async function fetchRelease({ apiUrl, repository, tag, token }) {
  const endpoint = tag
    ? `${apiUrl}/repos/${repository}/releases/tags/${encodeURIComponent(tag)}`
    : `${apiUrl}/repos/${repository}/releases/latest`;
  const headers = {
    Accept: "application/vnd.github+json",
    "X-GitHub-Api-Version": "2022-11-28",
    "User-Agent": "wattsup-download-links",
  };
  if (token) headers.Authorization = `Bearer ${token}`;
  const response = await fetch(endpoint, { headers });
  if (!response.ok) {
    const detail = await response.text();
    throw new Error(`GitHub release request failed (${response.status}): ${detail.slice(0, 300)}`);
  }
  return response.json();
}

async function main() {
  const repository = process.env.GITHUB_REPOSITORY;
  if (!repository) throw new Error("GITHUB_REPOSITORY is required");
  const apiUrl = (process.env.GITHUB_API_URL || "https://api.github.com").replace(/\/+$/, "");
  const tag = (process.env.RELEASE_TAG || "").trim();
  const token = process.env.GITHUB_TOKEN || "";
  const release = await fetchRelease({ apiUrl, repository, tag, token });
  if (release.draft) throw new Error(`Release ${release.tag_name} is still a draft`);
  const urls = downloadUrlsFromRelease(release);
  const html = readFileSync(SITE_PATH, "utf8");
  const result = applyDownloadLinks(html, urls);
  if (result.changed) writeFileSync(SITE_PATH, result.html);
  const summary = Object.entries(result.counts)
    .map(([edition, count]) => `${edition}=${count}`)
    .join(", ");
  console.log(
    `[downloads] ${release.tag_name}: ${urls.full} and ${urls.lite} (${summary}); ` +
    `${result.changed ? "website/index.html updated" : "already current"}`
  );
}

const isEntrypoint = process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url);
if (isEntrypoint) {
  main().catch((error) => {
    console.error(`[downloads] ${error.message}`);
    process.exit(1);
  });
}
