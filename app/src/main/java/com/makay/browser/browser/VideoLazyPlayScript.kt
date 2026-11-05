package com.makay.browser.browser

/**
 * Kaydırırken otomatik oynayan feed videolarını kontrol eder.
 * [delayMs]: ekranda sabit kalma süresi (0 = yalnızca kullanıcı dokununca oynar).
 */
object VideoLazyPlayScript {

    fun enable(delayMs: Int): String {
        val ms = delayMs.coerceIn(0, 10_000)
        return """
(function(){
  var DELAY_MS = $ms;
  if (window.__makayLazyVideo && window.__makayLazyVideoDelay === DELAY_MS) return;
  window.__makayLazyVideo = true;
  window.__makayLazyVideoDelay = DELAY_MS;
  var timers = new WeakMap();
  var allowed = new WeakSet();

  function clearTimer(v){
    var t = timers.get(v);
    if (t) { clearTimeout(t); timers.delete(v); }
  }

  function pauseVideo(v){
    clearTimer(v);
    try { if (!v.paused) v.pause(); } catch (e) {}
  }

  function armPlay(v){
    clearTimer(v);
    if (DELAY_MS <= 0) return;
    if (allowed.has(v)) {
      try { var p = v.play(); if (p && p.catch) p.catch(function(){}); } catch (e) {}
      return;
    }
    timers.set(v, setTimeout(function(){
      timers.delete(v);
      allowed.add(v);
      try {
        v.muted = v.muted || v.hasAttribute('muted');
        var p = v.play();
        if (p && p.catch) p.catch(function(){});
      } catch (e2) {}
    }, DELAY_MS));
  }

  function onVis(entries){
    entries.forEach(function(en){
      var v = en.target;
      if (!v || v.tagName !== 'VIDEO') return;
      if (en.isIntersecting && en.intersectionRatio >= 0.55) {
        armPlay(v);
      } else {
        allowed.delete(v);
        pauseVideo(v);
      }
    });
  }

  if (window.__makayLazyVideoIo) {
    try { window.__makayLazyVideoIo.disconnect(); } catch (e) {}
  }
  var io = null;
  try {
    io = new IntersectionObserver(onVis, { threshold: [0, 0.55, 0.9] });
    window.__makayLazyVideoIo = io;
  } catch (e3) {}

  function watch(v){
    if (!v) return;
    if (v.__makayLazy) {
      if (io) try { io.observe(v); } catch (e) {}
      return;
    }
    v.__makayLazy = true;
    try {
      v.setAttribute('preload', 'metadata');
      v.autoplay = false;
      v.removeAttribute('autoplay');
    } catch (e4) {}
    v.addEventListener('play', function(ev){
      if (allowed.has(v)) return;
      if (ev.isTrusted) {
        allowed.add(v);
        clearTimer(v);
        return;
      }
      try { v.pause(); } catch (e5) {}
    }, true);
    if (io) io.observe(v);
    else pauseVideo(v);
  }

  function scan(){
    document.querySelectorAll('video').forEach(watch);
  }

  scan();
  if (!window.__makayLazyVideoMo) {
    try {
      var mo = new MutationObserver(function(muts){
        for (var i = 0; i < muts.length; i++) {
          if (muts[i].addedNodes && muts[i].addedNodes.length) { scan(); break; }
        }
      });
      mo.observe(document.documentElement || document.body, { childList: true, subtree: true });
      window.__makayLazyVideoMo = mo;
    } catch (e6) {}
  }

  var scrolling = false, scrollT = 0;
  if (!window.__makayLazyVideoScroll) {
    window.__makayLazyVideoScroll = true;
    window.addEventListener('scroll', function(){
      scrolling = true;
      clearTimeout(scrollT);
      scrollT = setTimeout(function(){ scrolling = false; }, 180);
    }, {passive:true});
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
  }
})();
""".trimIndent()
    }

    /** Geriye dönük sabit — varsayılan 1.5 sn */
    val ENABLE: String get() = enable(1500)
}
