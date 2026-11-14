package com.makay.browser.browser

/**
 * Samsung tarzı hafif video politikası:
 * - MutationObserver YOK (sonsuz kaydırmada ana iş parçacığını kilitlemez)
 * - Yalnızca ilk tarama + kaydırma bitince seyrek yeniden tarama
 * - IntersectionObserver ile sınırlı sayıda video
 */
object VideoLazyPlayScript {

    fun enable(delayMs: Int): String {
        val ms = delayMs.coerceIn(0, 10_000)
        return """
(function(){
  var DELAY_MS = $ms;
  var api = window.__makayLazyVideoApi;
  if (api) { api.setDelay(DELAY_MS); return; }

  var timers = new WeakMap();
  var allowed = new WeakSet();
  var watched = new WeakSet();
  var io = null;
  var scrollT = 0;
  var lastRescan = 0;
  var MAX = 12;

  function clearTimer(v){
    var t = timers.get(v);
    if (t) { clearTimeout(t); timers.delete(v); }
  }
  function pauseVideo(v){
    clearTimer(v);
    try { if (v && !v.paused) v.pause(); } catch (e) {}
  }
  function armPlay(v){
    if (!v || DELAY_MS <= 0) return;
    clearTimer(v);
    if (allowed.has(v)) {
      try { var p = v.play(); if (p && p.catch) p.catch(function(){}); } catch (e) {}
      return;
    }
    timers.set(v, setTimeout(function(){
      timers.delete(v);
      allowed.add(v);
      try {
        // D14: Kullanıcı sesi açtıysa (volumechange ile işaretlenir) GERİ KAPATMA
        if (!v.__makayUserUnmuted) {
          v.muted = v.muted || v.hasAttribute('muted');
        }
        var p = v.play();
        if (p && p.catch) p.catch(function(){});
      } catch (e2) {}
    }, DELAY_MS));
  }

  try {
    io = new IntersectionObserver(function(entries){
      for (var i = 0; i < entries.length; i++) {
        var en = entries[i], v = en.target;
        if (!v || v.tagName !== 'VIDEO') continue;
        if (en.isIntersecting && en.intersectionRatio >= 0.65) armPlay(v);
        else { allowed.delete(v); pauseVideo(v); }
      }
    }, { threshold: [0, 0.65] });
  } catch (e3) { io = null; }

  function watch(v){
    if (!v || v.tagName !== 'VIDEO' || watched.has(v)) return;
    watched.add(v);
    // D14: Kullanıcının açtığı ses, sonraki arm/pause döngüsünde geri kapatılmasın
    try {
      v.addEventListener('volumechange', function(){
        if (!v.muted && v.volume > 0) v.__makayUserUnmuted = true;
      }, true);
    } catch (eV) {}
    try {
      v.setAttribute('preload', 'none');
      v.autoplay = false;
      v.removeAttribute('autoplay');
    } catch (e4) {}
    if (io) try { io.observe(v); } catch (e5) {}
  }

  function scanLimited(){
    var list = document.querySelectorAll('video');
    var n = Math.min(list.length, MAX);
    for (var i = 0; i < n; i++) watch(list[i]);
  }

  document.addEventListener('play', function(ev){
    var v = ev.target;
    if (!v || v.tagName !== 'VIDEO') return;
    if (allowed.has(v)) return;
    if (ev.isTrusted) { allowed.add(v); clearTimer(v); return; }
    try { v.pause(); } catch (e6) {}
  }, true);

  // MutationObserver yok — Samsung da kaydırırken DOM'u bu şekilde dinlemez
  scanLimited();
  window.addEventListener('scroll', function(){
    clearTimeout(scrollT);
    scrollT = setTimeout(function(){
      var now = Date.now();
      if (now - lastRescan < 2000) return;
      lastRescan = now;
      scanLimited();
    }, 500);
  }, {passive:true});

  window.__makayLazyVideoApi = {
    setDelay: function(ms){ DELAY_MS = ms|0; }
  };
})();
""".trimIndent()
    }

    val ENABLE: String get() = enable(2000)
}
