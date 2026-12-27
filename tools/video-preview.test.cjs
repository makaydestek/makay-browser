const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const vm = require('node:vm');
const test = require('node:test');

const source = readFileSync('app/src/main/java/com/makay/browser/browser/VideoLazyPlayScript.kt', 'utf8')
  .split('"""')[1];

function page(delay = 2000) {
  const videos = Array.from({length: 13}, () => ({
    tagName: 'VIDEO', paused: true, isConnected: true, autoplay: true, muted: false,
    addEventListener() {}, removeAttribute() {}, calls: 0,
    async play() {
      this.calls++;
      if (!this.muted) throw {name: 'NotAllowedError'};
      this.paused = false;
    }
  }));
  const observed = new Set(), timers = new Map();
  let notify;
  vm.runInNewContext(source.replace('$ms', delay).replace('$soundJs', 'true'), {
    window: {addEventListener() {}},
    document: {querySelectorAll: () => videos, addEventListener() {}},
    IntersectionObserver: class {
      constructor(fn) { notify = fn; }
      observe(v) { observed.add(v); }
    },
    setTimeout(fn, ms) { timers.set(fn, ms); return fn; },
    clearTimeout(fn) { timers.delete(fn); }
  });
  const video = videos[12];
  assert.ok(observed.has(video));
  return {
    video,
    visible(show) { notify([{target: video, isIntersecting: show, intersectionRatio: +show}]); },
    expire() { for (const [fn, ms] of timers) if (ms === 2000) fn(); }
  };
}

test('preserves site autoplay and retries blocked playback muted beyond card 12', async () => {
  const p = page();
  assert.equal(p.video.autoplay, true);
  p.visible(true);
  p.expire();
  await Promise.resolve();
  assert.equal(p.video.paused, false);
  assert.equal(p.video.calls, 2);
});

test('scrolling away cancels delayed playback', () => {
  const p = page();
  p.visible(true);
  p.visible(false);
  p.expire();
  assert.equal(p.video.calls, 0);
});

test('disabled autoplay leaves playback to the user', () => {
  const p = page(0);
  p.visible(true);
  p.expire();
  assert.equal(p.video.autoplay, false);
  assert.equal(p.video.calls, 0);
});
