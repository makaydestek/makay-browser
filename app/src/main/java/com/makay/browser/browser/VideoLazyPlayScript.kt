package com.makay.browser.browser

/**
 * Samsung tarzı hafif video politikası:
 * - MutationObserver YOK (sonsuz kaydırmada ana iş parçacığını kilitlemez)
 * - Yalnızca ilk tarama + kaydırma bitince seyrek yeniden tarama
 * - Her video yalnızca bir kez IntersectionObserver'a kaydedilir
 */
object VideoLazyPlayScript {

    fun enable(delayMs: Int, soundOn: Boolean = true): String {
        val ms = delayMs.coerceIn(0, 10_000)
        val soundJs = if (soundOn) "true" else "false"
        return """
(function(){
  var DELAY_MS = $ms;
  var SOUND_ON = $soundJs;
  var api = window.__makayLazyVideoApi;
  if (api) { api.setDelay(DELAY_MS); api.setSound(SOUND_ON); return; }

  var timers = new WeakMap();
  var dipTimers = new WeakMap();
  var allowed = new WeakSet();
  var watched = new WeakSet();
  var io = null;
  var scrollT = 0;
  var notifiedSound = SOUND_ON;
  var soundTimer = 0;
  var lastGestureAt = 0;
  function markGesture(){ lastGestureAt = Date.now(); }
  try {
    document.addEventListener('pointerdown', markGesture, true);
    document.addEventListener('touchstart', markGesture, true);
    document.addEventListener('keydown', markGesture, true);
  } catch (eG) {}
  function notifySound(on){
    if (notifiedSound === on) return;
    notifiedSound = on;
    try { if (window.MakayBridge && MakayBridge.onVideoSound) MakayBridge.onVideoSound(!!on); } catch (eN) {}
  }
  function saveSound(on){
    if (soundTimer) { clearTimeout(soundTimer); soundTimer = 0; }
    if (on) { SOUND_ON = true; notifySound(true); return; }
    soundTimer = setTimeout(function(){
      soundTimer = 0;
      SOUND_ON = false;
      notifySound(false);
    }, 600);
  }
  function applySound(v){
    if (!SOUND_ON || !v || !v.muted || v.__makayAutoMuted) return;
    try {
      v.muted = false;
      if (v.volume === 0) v.volume = 1;
    } catch (eS) {}
  }

  function clearTimer(v){
    var t = timers.get(v);
    if (t) { clearTimeout(t); timers.delete(v); }
  }
  function pauseVideo(v){
    clearTimer(v);
    try { if (v && !v.paused) v.pause(); } catch (e) {}
  }
  function clearDip(v){
    var t = dipTimers.get(v);
    if (t) { clearTimeout(t); dipTimers.delete(v); }
  }
  function isMiniPlayer(v){
    try {
      if (document.pictureInPictureElement === v) return true;
      var p = v;
      for (var depth = 0; p && depth < 7; depth++, p = p.parentElement) {
        var cls = '';
        try { cls = (p.className && p.className.toString ? p.className.toString() : '') + ' ' +
          (p.id || '') + ' ' + (p.getAttribute('aria-label') || '') + ' ' + (p.getAttribute('title') || ''); } catch (eC) {}
        var miniName = /mini.?player|picture.?in.?picture|floating.?player|sticky.?player|video.?pip/i.test(cls);
        var position = '';
        try { position = window.getComputedStyle(p).position || ''; } catch (eS) {}
        if (!miniName && position !== 'fixed' && position !== 'sticky') continue;
        var r = v.getBoundingClientRect();
        var visibleWidth = Math.min(r.right, window.innerWidth) - Math.max(r.left, 0);
        var visibleHeight = Math.min(r.bottom, window.innerHeight) - Math.max(r.top, 0);
        return visibleWidth >= 32 && visibleHeight >= 24;
      }
    } catch (e) {}
    return false;
  }
  // 3: Döndürme / sekme geçişinde viewport anlık küçüldüğü için IntersectionObserver
  // oranı 0.65'in altına düşüyordu — hemen pause + allowed silmek, dönüşte DELAY_MS
  // kadar (varsayılan 2 sn) duraklamaya yol açıyordu. Dip olayı gecikmeli ele alınır:
  // Mini-player dönüşümüne zaman tanımak için 900 ms sonra hâlâ görünmüyorsa
  // duraklat. Sticky/fixed veya PiP oyuncuları görünürlük oranından bağımsız korunur.
  // allowed SİLİNMEZ ki görünürlük
  // geri geldiğinde armPlay anında oynatsın.
  function dipPause(v){
    if (dipTimers.has(v)) return;
    dipTimers.set(v, setTimeout(function(){
      dipTimers.delete(v);
      var frac = 0;
      try {
        var r = v.getBoundingClientRect();
        var w = r.width, h = r.height;
        if (w > 0 && h > 0) {
          var x = Math.max(0, Math.min(r.right, window.innerWidth) - Math.max(r.left, 0));
          var y = Math.max(0, Math.min(r.bottom, window.innerHeight) - Math.max(r.top, 0));
          frac = (x * y) / (w * h);
        }
      } catch (e) { return; }
      if (frac < 0.6 && !isMiniPlayer(v)) pauseVideo(v);
    }, 900));
  }
  function playVisible(v){
    if (DELAY_MS <= 0 || !v.isConnected || !v.paused) return;
    try {
      applySound(v);
      var p = v.play();
      if (p && p.catch) p.catch(function(err){
        // WebView sesli oynatmayı engellerse önizlemeyi sessiz dene.
        if (!err || err.name !== 'NotAllowedError' || v.muted || v.__makayUserUnmuted ||
            !v.paused || !v.isConnected || dipTimers.has(v) || DELAY_MS <= 0) return;
        v.__makayAutoMuted = true;
        v.muted = true;
        return v.play();
      }).catch(function(){});
    } catch (e) {}
  }
  function armPlay(v){
    if (!v || DELAY_MS <= 0) return;
    clearTimer(v);
    if (allowed.has(v)) {
      playVisible(v);
      return;
    }
    timers.set(v, setTimeout(function(){
      timers.delete(v);
      if (DELAY_MS <= 0 || !v.isConnected || !v.paused) return;
      allowed.add(v);
      playVisible(v);
    }, DELAY_MS));
  }

  try {
    io = new IntersectionObserver(function(entries){
      for (var i = 0; i < entries.length; i++) {
        var en = entries[i], v = en.target;
        if (!v || v.tagName !== 'VIDEO') continue;
        if (en.isIntersecting && en.intersectionRatio >= 0.65) {
          clearDip(v);
          armPlay(v);
        } else {
          clearTimer(v);
          dipPause(v);
        }
      }
    }, { threshold: [0, 0.65] });
  } catch (e3) { io = null; }

  function watch(v){
    if (!v || v.tagName !== 'VIDEO' || watched.has(v)) return;
    watched.add(v);
    // D14: Kullanıcının açtığı ses, sonraki arm/pause döngüsünde geri kapatılmasın.
    // Ses tercihi kalıcıdır: kullanıcı dokunarak açtıysa açık, kapattıysa kapalı kalır.
    try {
      v.addEventListener('volumechange', function(){
        var userAction = lastGestureAt > 0 && (Date.now() - lastGestureAt) < 2000;
        if (!v.muted && v.volume > 0) {
          v.__makayUserUnmuted = true;
          v.__makayAutoMuted = false;
          if (userAction) saveSound(true);
        } else if (v.muted) {
          if (v.__makayAutoMuted) return;
          if (userAction) saveSound(false);
        }
      }, true);
    } catch (eV) {}
    applySound(v);
    // 3: Son oynatma zamanı — döndürme sonrası sitenin yeniden başlattığı
    // programatik play() "yeni oynatma" sayılmayıp duraklatılmasın.
    try {
      v.addEventListener('playing', function(){ v.__makayPlayAt = Date.now(); }, true);
    } catch (eP) {}
    // Sitenin fareyle başlattığı önizlemelerin preload/autoplay ayarlarını koru.
    if (DELAY_MS <= 0) {
      v.autoplay = false;
      v.removeAttribute('autoplay');
    }
    if (io) try { io.observe(v); } catch (e5) {}
  }

  function scanVideos(){
    var list = document.querySelectorAll('video');
    for (var i = 0; i < list.length; i++) watch(list[i]);
  }

  document.addEventListener('play', function(ev){
    var v = ev.target;
    if (!v || v.tagName !== 'VIDEO') return;
    if (SOUND_ON) applySound(v);
    if (DELAY_MS <= 0) return;
    if (allowed.has(v)) return;
    if (ev.isTrusted) { allowed.add(v); clearTimer(v); return; }
    // 3: Kısa süre önce oynayan videonun (döndürme / sekme geçişi) yeniden
    // başlatılması duraklatılmaz — 1-2 sn donma şikayeti bu koddan geliyordu.
    if (v.__makayPlayAt && (Date.now() - v.__makayPlayAt) < 5000) {
      allowed.add(v); clearTimer(v); return;
    }
    try { v.pause(); } catch (e6) {}
  }, true);

  // MutationObserver yok — Samsung da kaydırırken DOM'u bu şekilde dinlemez
  scanVideos();
  window.addEventListener('scroll', function(){
    clearTimeout(scrollT);
    scrollT = setTimeout(scanVideos, 500);
  }, {passive:true});

  window.__makayLazyVideoApi = {
    setDelay: function(ms){ DELAY_MS = ms|0; },
    setSound: function(on){ SOUND_ON = !!on; notifiedSound = !!on; }
  };
})();
""".trimIndent()
    }

    val ENABLE: String get() = enable(2000)
}
