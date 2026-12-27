const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const vm = require('node:vm');
const test = require('node:test');

const source = readFileSync('app/src/main/java/com/makay/browser/browser/AdHideScript.kt', 'utf8')
  .split('"""')[1];

function rect(left, top, width, height) {
  return { left, top, right: left + width, bottom: top + height, width, height };
}

function element(tag, options = {}) {
  const attrs = Object.assign({}, options.attributes);
  const el = {
    tagName: tag.toUpperCase(),
    id: options.id || '',
    className: options.className || '',
    title: options.title || '',
    textContent: options.textContent || '',
    children: options.children || [],
    parentElement: options.parentElement || null,
    overlayNodes: options.overlayNodes || null,
    offsetParent: options.offsetParent === undefined ? {} : options.offsetParent,
    offsetHeight: options.height ?? 100,
    offsetWidth: options.width ?? 200,
    paused: options.paused ?? true,
    ended: options.ended ?? false,
    readyState: options.readyState ?? 4,
    isConnected: options.isConnected ?? true,
    duration: options.duration ?? 8,
    currentTime: options.currentTime ?? 0,
    playbackRate: options.playbackRate ?? 1,
    muted: options.muted ?? false,
    currentSrc: options.currentSrc || '',
    src: options.src || options.currentSrc || '',
    fastSeekCalls: 0,
    style: {
      display: '',
      visibility: '',
      setProperty(name, value) { this[name] = value; },
    },
    getBoundingClientRect() { return this._rect || rect(0, 0, 200, 100); },
    getAttribute(name) {
      if (Object.prototype.hasOwnProperty.call(attrs, name)) return attrs[name];
      if (name === 'title') return this.title || null;
      return null;
    },
    setAttribute(name, value) { attrs[name] = String(value); },
    removeAttribute(name) { delete attrs[name]; },
    contains(other) {
      for (let cur = other; cur; cur = cur.parentElement) if (cur === this) return true;
      return false;
    },
    closest(selector) {
      const parts = selector.split(',').map(s => s.trim());
      for (let cur = this; cur; cur = cur.parentElement) {
        for (const part of parts) {
          if (part.startsWith('.') && cur.className.split(/\s+/).includes(part.slice(1))) return cur;
          if (part === '[data-ad-media="true"]' && cur.getAttribute('data-ad-media') === 'true') return cur;
          if (part.startsWith('a[') && cur.tagName === 'A' && cur.getAttribute('href')) return cur;
        }
      }
      return null;
    },
    querySelectorAll(selector) {
      if (this.overlayNodes && selector.includes('reklam')) return this.overlayNodes;
      return [];
    },
    querySelector(selector) {
      if (options.querySelector && options.querySelector[selector] !== undefined) {
        return options.querySelector[selector];
      }
      return this.querySelectorAll(selector)[0] || null;
    },
    addEventListener() {},
    appendChild(child) { this.children.push(child); return child; },
    click() {},
    fastSeek(t) { this.fastSeekCalls++; this.currentTime = t; },
  };
  el._rect = options.rect || rect(0, 0, 200, 100);
  for (const child of el.children) child.parentElement = el;
  return el;
}

function load(options = {}) {
  const videos = options.videos || [];
  const document = {
    baseURI: 'https://site.test/',
    body: element('body'),
    documentElement: element('html'),
    head: element('head'),
    getElementById() { return null; },
    createElement(tag) { return element(tag); },
    querySelectorAll(selector) {
      if (selector === 'video') return videos;
      if (options.bySelector && options.bySelector[selector]) return options.bySelector[selector];
      if (selector === 'iframe') return [];
      if (selector.includes('iframe[src]')) return [];
      if (selector.includes('a[href], iframe[src]')) return [];
      if (selector.includes('[class*="reklam"]')) {
        if (options.adBoxes && selector.includes('[class*="advert"]')) return options.adBoxes;
        if (options.adish && selector.includes('[class*="bonus"]')) return options.adish;
      }
      return [];
    },
    addEventListener() {},
  };
  const window = {
    innerWidth: 1280,
    innerHeight: 800,
    getComputedStyle(el) { return { position: el._position || 'static', cursor: 'default' }; },
    top: null,
  };
  window.top = window;
  let tick = null;
  vm.runInNewContext(source, {
    window,
    document,
    location: { hostname: 'site.test' },
    URL,
    Date,
    setInterval(fn) { tick = fn; return 1; },
    clearInterval() {},
  });
  assert.equal(typeof tick, 'function');
  return { tick, document, window };
}

test('short foreign content video is never treated as an ad', () => {
  const v = element('video', {
    paused: false, duration: 8, currentSrc: 'https://cdn.other.test/clip.mp4',
    rect: rect(10, 10, 640, 360),
  });
  const { tick } = load({ videos: [v] });
  tick();
  assert.equal(v.fastSeekCalls, 0);
  assert.equal(v.currentTime, 0);
  assert.equal(v.playbackRate, 1);
  assert.equal(v.muted, false);
});

test('short video whose URL only mentions a brand in query string is preserved', () => {
  const v = element('video', {
    paused: false, duration: 8,
    currentSrc: 'https://cdn.other.test/clip.mp4?ref=hugobet',
    rect: rect(10, 10, 640, 360),
  });
  const { tick } = load({ videos: [v] });
  tick();
  assert.equal(v.fastSeekCalls, 0);
  assert.equal(v.playbackRate, 1);
  assert.equal(v.muted, false);
});

test('short video from a gambling brand host is still skipped', () => {
  const v = element('video', {
    paused: false, duration: 8, currentSrc: 'https://hugobet.com/preroll.mp4',
    rect: rect(10, 10, 640, 360),
  });
  const { tick } = load({ videos: [v] });
  tick();
  assert.equal(v.fastSeekCalls, 1);
  assert.equal(v.currentTime, 7.95);
  assert.equal(v.playbackRate, 16);
  assert.equal(v.muted, true);
});

test('gambling sponsor overlay is hidden without skipping a content video', () => {
  const v = element('video', {
    paused: false, duration: 6, currentSrc: 'https://cdn.other.test/clip.mp4',
    rect: rect(10, 10, 640, 360),
  });
  const overlay = element('div', {
    className: 'sponsor-banner',
    textContent: 'HugoBet hoş geldin bonusu',
    rect: rect(20, 20, 300, 50),
  });
  overlay._position = 'absolute';
  const player = element('div', { children: [v, overlay], overlayNodes: [overlay] });
  v.parentElement = player;
  overlay.parentElement = player;
  const { tick } = load({ videos: [v] });
  tick();
  assert.equal(overlay.style.display, 'none');
  assert.equal(v.fastSeekCalls, 0);
  assert.equal(v.playbackRate, 1);
  assert.equal(v.muted, false);
});

test('short video with a brand-like word inside an unrelated host is preserved', () => {
  const v = element('video', {
    paused: false, duration: 8, currentSrc: 'https://alphabet.example/clip.mp4',
    rect: rect(10, 10, 640, 360),
  });
  const { tick } = load({ videos: [v] });
  tick();
  assert.equal(v.fastSeekCalls, 0);
  assert.equal(v.playbackRate, 1);
});

test('playback rate and mute are restored when the ad video disappears', () => {
  const v = element('video', {
    paused: false, duration: 8, currentSrc: 'https://hugobet.com/preroll.mp4',
    rect: rect(10, 10, 640, 360),
  });
  const { tick } = load({ videos: [v] });
  tick();
  assert.equal(v.playbackRate, 16);
  assert.equal(v.muted, true);
  v.paused = true;
  v.offsetParent = null;
  tick();
  assert.equal(v.playbackRate, 1);
  assert.equal(v.muted, false);
});

test('gambling banner container holding a normal video is not hidden', () => {
  const contentVideo = element('video', {
    paused: true, duration: 60, currentSrc: 'https://cdn.other.test/movie.mp4',
  });
  const box = element('div', {
    className: 'banner',
    textContent: 'Casino bonus',
    rect: rect(0, 0, 400, 300),
    querySelector: { video: contentVideo },
  });
  const plainBox = element('div', {
    className: 'banner',
    textContent: 'Casino bonus',
    rect: rect(500, 0, 300, 100),
  });
  const { tick } = load({ adBoxes: [box, plainBox] });
  tick();
  assert.notEqual(box.style.display, 'none');
  assert.equal(box.getAttribute('data-makay-gamble'), null);
  assert.equal(plainBox.style.display, 'none');
});

test('static sibling text with gambling word is not hidden unless it overlaps video', () => {
  const v = element('video', {
    paused: false, duration: 60, currentSrc: 'https://site.test/movie.mp4',
    rect: rect(10, 10, 640, 360),
  });
  const title = element('h1', {
    className: 'title',
    textContent: 'Casino hakkında belgesel',
    rect: rect(10, 400, 640, 40),
  });
  const parent = element('div', { children: [v, title], overlayNodes: [] });
  v.parentElement = parent;
  title.parentElement = parent;
  parent.parentElement = element('body');
  const { tick } = load({ videos: [v] });
  tick();
  assert.notEqual(title.style.display, 'none');
  assert.equal(title.getAttribute('data-makay-gamble'), null);
});
