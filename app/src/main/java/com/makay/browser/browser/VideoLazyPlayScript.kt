package com.makay.browser.browser

/**
 * Hafif video kontrolü — kaydırırken DOM tarama / MutationObserver fırtınası yapmaz.
 * Scroll sırasında iş ertelenir; idle olunca sınırlı sayıda video izlenir.
 */
object VideoLazyPlayScript {

    fun enable(delayMs: Int): String {
        val ms = delayMs.coerceIn(0, 10_000)
        return """
(function(){
  var DELAY_MS = $ms;
  var api = window.__makayLazyVideoApi;
  if (api) {
    api.setDelay(DELAY_MS);
    return;
  }

  var timers = new WeakMap();
  var allowed = new WeakSet();
  var watched = new Set();
  var pendingNodes = [];
  var scrolling = false;
  var scrollIdleT = 0;
  var mutT = 0;
  var io = null;
  var MAX_WATCH = 16;

  function clearTimer(v){
    var t = timers.get(v);
    if (t) { clearTimeout(t); timers.delete(v); }
  }

  function pauseVideo(v){
    clearTimer(v);
    try { if (v && !v.paused) v.pause(); } catch (e) {}
  }

  function armPlay(v){
    if (!v || DELAY_MS <= 0 || scrolling) return;
    clearTimer(v);
    if (allowed.has(v)) {
      try { var p = v.play(); if (p && p.catch) p.catch(function(){}); } catch (e) {}
      return;
    }
    timers.set(v, setTimeout(function(){
      timers.delete(v);
      if (scrolling) return;
      allowed.add(v);
      try {
        v.muted = v.muted || v.hasAttribute('muted');
        var p = v.play();
        if (p && p.catch) p.catch(function(){});
      } catch (e2) {}
    }, DELAY_MS));
  }

  function onVis(entries){
    if (scrolling) return;
    for (var i = 0; i < entries.length; i++) {
      var en = entries[i];
      var v = en.target;
      if (!v || v.tagName !== 'VIDEO') continue;
      if (en.isIntersecting && en.intersectionRatio >= 0.6) armPlay(v);
      else { allowed.delete(v); pauseVideo(v); }
    }
  }

  try {
    io = new IntersectionObserver(onVis, { threshold: [0, 0.6], rootMargin: '0px' });
  } catch (e3) { io = null; }

  function pruneWatched(){
    if (watched.size <= MAX_WATCH) return;
    var list = Array.from(watched);
    var drop = list.length - MAX_WATCH;
    for (var i = 0; i < drop; i++) {
      var v = list[i];
      watched.delete(v);
      try { if (io) io.unobserve(v); } catch (e) {}
      pauseVideo(v);
      allowed.delete(v);
    }
  }

  function watch(v){
    if (!v || v.tagName !== 'VIDEO' || watched.has(v)) return;
    if (!v.isConnected) return;
    watched.add(v);
    try {
      v.setAttribute('preload', 'none');
      v.autoplay = false;
      v.removeAttribute('autoplay');
    } catch (e4) {}
    if (io) try { io.observe(v); } catch (e5) {}
    pruneWatched();
  }

  function collectVideos(root, out){
    if (!root) return;
    if (root.tagName === 'VIDEO') { out.push(root); return; }
    if (root.querySelectorAll) {
      var list = root.querySelectorAll('video');
      for (var i = 0; i < list.length; i++) out.push(list[i]);
    }
  }

  function flushPending(){
    if (scrolling) return;
    var batch = pendingNodes;
    pendingNodes = [];
    var found = [];
    for (var i = 0; i < batch.length; i++) collectVideos(batch[i], found);
    for (var j = 0; j < found.length; j++) watch(found[j]);
  }

  function queueNode(n){
    if (!n || n.nodeType !== 1) return;
    pendingNodes.push(n);
    if (pendingNodes.length > 40) pendingNodes = pendingNodes.slice(-20);
  }

  function initialScan(){
    var list = document.querySelectorAll('video');
    var n = Math.min(list.length, MAX_WATCH);
    for (var i = 0; i < n; i++) watch(list[i]);
  }

  function onScroll(){
    scrolling = true;
    // Kaydırırken bekleyen oynatma zamanlayıcılarını iptal et
    watched.forEach(function(v){ clearTimer(v); });
    clearTimeout(scrollIdleT);
    scrollIdleT = setTimeout(function(){
      scrolling = false;
      flushPending();
    }, 320);
  }

  window.addEventListener('scroll', onScroll, {passive:true, capture:true});

  try {
    var mo = new MutationObserver(function(muts){
      if (scrolling) {
        // Scroll sırasında sadece kuyruğa al, tarama yapma
        for (var i = 0; i < muts.length; i++) {
          var ns = muts[i].addedNodes;
          if (!ns) continue;
          for (var j = 0; j < ns.length; j++) queueNode(ns[j]);
        }
        return;
      }
      clearTimeout(mutT);
      for (var a = 0; a < muts.length; a++) {
        var nodes = muts[a].addedNodes;
        if (!nodes) continue;
        for (var b = 0; b < nodes.length; b++) queueNode(nodes[b]);
      }
      mutT = setTimeout(flushPending, 400);
    });
    mo.observe(document.documentElement || document.body, { childList: true, subtree: true });
  } catch (e6) {}

  document.addEventListener('play', function(ev){
    var v = ev.target;
    if (!v || v.tagName !== 'VIDEO') return;
    if (allowed.has(v)) return;
    if (ev.isTrusted) {
      allowed.add(v);
      clearTimer(v);
      return;
    }
    try { v.pause(); } catch (e7) {}
  }, true);

  initialScan();

  window.__makayLazyVideoApi = {
    setDelay: function(ms){ DELAY_MS = ms|0; }
  };
})();
""".trimIndent()
    }

    val ENABLE: String get() = enable(2000)
}
