import {
  copyFileSync,
  existsSync,
  mkdirSync,
  readdirSync,
  statSync,
} from 'node:fs';
import path from 'node:path';

const resultsDirectory = path.resolve(process.cwd(), 'test-results');
const targetDirectory = path.resolve(process.cwd(), '../docs/demo');
const target = path.join(targetDirectory, 'blossom-demo.webm');

function findVideos(directory) {
  if (!existsSync(directory)) {
    return [];
  }
  return readdirSync(directory).flatMap((entry) => {
    const fullPath = path.join(directory, entry);
    if (statSync(fullPath).isDirectory()) {
      return findVideos(fullPath);
    }
    return fullPath.endsWith('.webm') ? [fullPath] : [];
  });
}

const videos = findVideos(resultsDirectory).sort(
  (left, right) => statSync(right).mtimeMs - statSync(left).mtimeMs,
);

if (videos.length === 0) {
  console.error('No demo video found. Run `npm run demo` first.');
  process.exit(1);
}

mkdirSync(targetDirectory, { recursive: true });
copyFileSync(videos[0], target);
console.log(`Copied ${videos[0]} -> ${target}`);
