// Renders the Play Store icon and feature graphic from the HTML sources next to this file.
// Usage: node store/render.js   (needs Playwright with Chromium)
const path = require('path');
const { chromium } = require('playwright');

const out = path.join(__dirname, '..', 'fastlane', 'metadata', 'android', 'en-US', 'images');
const jobs = [
  { src: 'icon.html', file: 'icon.png', width: 512, height: 512 },
  { src: 'feature.html', file: 'featureGraphic.png', width: 1024, height: 500 },
];

(async () => {
  const browser = await chromium.launch();
  for (const job of jobs) {
    const page = await browser.newPage({ viewport: { width: job.width, height: job.height }, deviceScaleFactor: 1 });
    await page.goto('file://' + path.join(__dirname, job.src));
    await page.screenshot({ path: path.join(out, job.file), omitBackground: false });
    console.log('wrote', job.file);
  }
  await browser.close();
})();
