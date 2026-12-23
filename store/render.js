// Renders the Play Store icon, feature graphic and phone screenshots from the HTML sources next to this file.
// Usage: node store/render.js   (needs Playwright with Chromium)
// The app screens in store/screens come from the screenshot tests, rendered without the cached cover
// images so posters are gradients (see fastlane/README.md).
const path = require('path');
const fs = require('fs');
const { chromium } = require('playwright');

const out = path.join(__dirname, '..', 'fastlane', 'metadata', 'android', 'en-US', 'images');
const shots = [
  ['01_up_next', 'Never lose your place', 'Up next, upcoming episodes and time left'],
  ['02_movies_tv', 'Find your next watch', 'Trending, top 10 and picks for you'],
  ['03_anime', 'Anime, every season', 'Airing countdowns, top 10 and manga too'],
  ['04_anilist_lists', 'Your AniList, in sync', 'Progress, scores and custom lists in one tap'],
  ['05_stats', 'Stats worth sharing', 'Your Trakt and AniList history, charted'],
  ['06_community', 'Watch with friends', 'Follow people, like and reply'],
  ['07_discussions', 'Talk about it', 'AniList discussions, with spoilers kept hidden'],
  ['08_make_it_yours', 'Make it yours', '11 colour palettes and 10 app icons'],
];
const jobs = [
  { url: 'icon.html', file: 'icon.png', width: 512, height: 512 },
  { url: 'feature.html', file: 'featureGraphic.png', width: 1024, height: 500 },
  ...shots.map(([screen, title, sub]) => ({
    url: 'screenshot.html#' + encodeURIComponent([screen, title, sub].join('|')),
    file: path.join('phoneScreenshots', screen + '.jpg'),
    type: 'jpeg',
    width: 1080,
    height: 1920,
  })),
];

(async () => {
  fs.mkdirSync(path.join(out, 'phoneScreenshots'), { recursive: true });
  const browser = await chromium.launch();
  for (const job of jobs) {
    const page = await browser.newPage({ viewport: { width: job.width, height: job.height }, deviceScaleFactor: 1 });
    await page.goto('file://' + path.join(__dirname, job.url));
    await page.evaluate(() => Promise.all([...document.images].map((i) => i.decode().catch(() => {}))));
    await page.screenshot({ path: path.join(out, job.file), ...(job.type ? { type: job.type, quality: 90 } : {}) });
    console.log('wrote', job.file);
  }
  await browser.close();
})();
