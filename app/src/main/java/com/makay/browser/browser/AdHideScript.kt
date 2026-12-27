package com.makay.browser.browser

import org.json.JSONArray

/**
 * Kozmetik + video skip katmanı (uBlock Origin: network first, cosmetic second).
 * Ağda kesilemeyen yer tutucuları / native sponsorları gizler; düşük CSS kuralı sayısı.
 *
 * 2026-11: Bahis / iddaa / casino sponsor videoları (ör. HugoBet) için
 * marka + kampanya metni tabanlı kapsayıcı gizleme ve genişletilmiş atla düğmeleri.
 */
object AdHideScript {
    fun withCustomFilters(filters: Collection<String>, allowedSites: Collection<String> = emptySet()): String {
        val cleaned = filters.map { it.trim().lowercase() }.filter(String::isNotEmpty).distinct()
        val allowed = allowedSites.map { it.trim().lowercase().removePrefix("www.") }
            .filter(String::isNotEmpty).distinct()
        return ENABLE
            .replace("var USER_FILTERS = [];", "var USER_FILTERS = ${JSONArray(cleaned).toString()};")
            .replace("var ALLOWED_SITES = [];", "var ALLOWED_SITES = ${JSONArray(allowed).toString()};")
    }

    const val ENABLE = """
(function(){
  if (window.__makayAdHide) return;
  window.__makayAdHide = true;
  var CSS = [
    /* --- Google / programatik --- */
    'iframe[src*="doubleclick"]','iframe[src*="googlesyndication"]','iframe[src*="pagead"]',
    'iframe[src*="imasdk"]','iframe[id*="google_ads"]','iframe[name*="google_ads"]',
    'div[id*="google_ads"]','div[class*="google-auto-placed"]',
    'div[class*="adsbygoogle"]','ins.adsbygoogle','ins[data-ad-client]',
    'div[data-ad-client]','div[data-google-query-id]','div[data-ad-slot]',
    'div[id^="div-gpt-ad"]','div[id^="google_ads_iframe"]',
    /* --- EasyList tarzı genel sınıflar (dar tutuldu) --- */
    '.ad-banner','.ad-box','.ad-container','.ad-content','.ad-wrapper',
    '.ad-slot','.ad-unit','.adunit','.ad_unit','.ad-placeholder',
    '.adsbox','.adsbygoogle','.advert','.advertisement','.advertising',
    '.sponsored','.sponsored-content','.SponsoredContent','.is-sponsored',
    '[class^="ad-"][class*="banner"]','[class*=" ad-banner"]',
    'div[class*="sponsored-content"]','div[class*="SponsoredContent"]',
    'aside[class*="advert"]','aside[id*="advert"]',
    /* --- Taboola / Outbrain / native --- */
    'div[id*="taboola"]','div[id*="outbrain"]','div[class*="taboola"]',
    'div[class*="outbrain"]','div[class*="rc-cta"]','div[class*="trc_"]',
    'div[data-widget-id*="taboola"]','div[id*="mgid"]','div[class*="mgbox"]',
    'div[class*="revcontent"]','div[id*="revcontent"]',
    /* --- Video / pre-roll kutuları --- */
    'div[class*="video-ad-container"]','div[class*="preroll-ad"]',
    'div[class*="ad-container"]','div[class*="midroll"]','div[class*="pre-roll"]',
    'div[class*="video-ads"]','div[id*="video-ads"]','div[class*="ima-ad"]',
    'div[class*="ads-player"]','div[class*="player-ads"]',
    /* --- YouTube --- */
    'ytd-ad-slot-renderer','ytd-player-legacy-desktop-watch-ads-renderer',
    'ytd-in-feed-ad-layout-renderer','ytd-action-companion-ad-renderer',
    'ytd-display-ad-renderer','ytd-promoted-sparkles-web-renderer',
    'ytd-promoted-video-renderer','ytd-ad-slot-renderer',
    'ytd-engagement-panel-section-list-renderer[target-id="engagement-panel-ads"]',
    '.ytp-ad-overlay-container','.ytp-ad-image-overlay','.ytp-ad-text-overlay',
    '.ytp-ad-progress-list','.ytp-ad-player-overlay-layout',
    '.ytp-ad-player-overlay','.ytp-ad-survey','.ytp-ad-action-interstitial',
    'div[aria-label*="Reklam"]','div[aria-label*="Advertisement"]',
    'div[aria-label*="Sponsored"]','div[aria-label*="Sponsorlu"]',
    /* --- Push / overlay spam --- */
    'div[class*="push-notification"]','div[id*="onesignal"]',
    'div[class*="onesignal"]','div[class*="webpush"]',
    /* --- Bahis / iddaa / casino iframe + marka --- */
    'iframe[src*="bahis"]','iframe[src*="casino"]','iframe[src*="iddaa"]',
    'iframe[src*="casibom"]','iframe[src*="betx"]','iframe[src*="jojobet"]',
    'iframe[src*="mobilbahis"]','iframe[src*="meritking"]','iframe[src*="casinomaxi"]',
    'iframe[src*="betboo"]','iframe[src*="superbahis"]','iframe[src*="holiganbet"]',
    'iframe[src*="marsbahis"]','iframe[src*="matadorbet"]','iframe[src*="kralbet"]',
    'iframe[src*="reklamstore"]','iframe[src*="adbetnetwork"]','iframe[src*="bethub"]',
    'iframe[src*="casinoroyal"]','iframe[src*="casino-royal"]','iframe[src*="bets10"]',
    'iframe[src*="hugobet"]','iframe[src*="pusulabet"]','iframe[src*="grandpashabet"]',
    'iframe[src*="goldenbahis"]','iframe[src*="restbet"]','iframe[src*="baywin"]',
    'iframe[src*="betpark"]','iframe[src*="betlike"]','iframe[src*="betturkey"]',
    'iframe[src*="melbet"]','iframe[src*="perabet"]','iframe[src*="tipobet"]',
    'iframe[src*="mariobet"]','iframe[src*="matbet"]','iframe[src*="tempobet"]',
    'iframe[src*="timebet"]','iframe[src*="superbetin"]','iframe[src*="supertotobet"]',
    'iframe[src*="sportotobet"]','iframe[src*="totobet"]','iframe[src*="vdcasino"]',
    'iframe[src*="venusbet"]','iframe[src*="piabet"]','iframe[src*="sahabet"]',
    'iframe[src*="setrabet"]','iframe[src*="lunabet"]','iframe[src*="limanbet"]',
    'iframe[src*="lordcasino"]','iframe[src*="royalbet"]','iframe[src*="ultrabet"]',
    'iframe[src*="vodobet"]','iframe[src*="yildizbet"]','iframe[src*="nesine"]',
    'iframe[src*="bilyoner"]','iframe[src*="tuttur"]',
    'a[href*="casinoroyal"]','a[href*="casino-royal"]','a[href*="casibom"]',
    'a[href*="betx."]','a[href*="//betx"]','a[href*="jojobet"]',
    'a[href*="mobilbahis"]','a[href*="meritking"]','a[href*="casinomaxi"]',
    'a[href*="bets10."]','a[href*="holiganbet"]','a[href*="marsbahis"]',
    'a[href*="superbahis"]','a[href*="betboo"]','a[href*="betnano"]','a[href*="betasus"]',
    'a[href*="matadorbet"]','a[href*="kralbet"]','a[href*="sekabet"]','a[href*="imajbet"]',
    'a[href*="reklamstore"]','a[href*="adbetnetwork"]','a[href*="winaffiliates"]',
    'a[href*="artemisaffiliates"]','a[href*="bethub.io"]',
    'a[href*="hugobet"]','a[href*="pusulabet"]','a[href*="grandpashabet"]',
    'a[href*="goldenbahis"]','a[href*="restbet"]','a[href*="baywin"]',
    'a[href*="betpark"]','a[href*="betlike"]','a[href*="betturkey"]',
    'a[href*="melbet"]','a[href*="perabet"]','a[href*="tipobet"]',
    'a[href*="mariobet"]','a[href*="matbet"]','a[href*="tempobet"]',
    'a[href*="timebet"]','a[href*="superbetin"]','a[href*="supertotobet"]',
    'a[href*="sportotobet"]','a[href*="totobet"]','a[href*="vdcasino"]',
    'a[href*="venusbet"]','a[href*="piabet"]','a[href*="sahabet"]',
    'a[href*="setrabet"]','a[href*="lunabet"]','a[href*="limanbet"]',
    'a[href*="lordcasino"]','a[href*="royalbet"]','a[href*="ultrabet"]',
    'a[href*="vodobet"]','a[href*="yildizbet"]','a[href*="nesine.com"]',
    'a[href*="bilyoner"]','a[href*="tuttur"]',
    'img[src*="casibom"]','img[src*="casinoroyal"]','img[src*="jojobet"]',
    'img[src*="mobilbahis"]','img[src*="meritking"]',
    'img[src*="hugobet"]','img[src*="pusulabet"]','img[src*="grandpashabet"]',
    'img[src*="goldenbahis"]','img[src*="restbet"]','img[src*="baywin"]',
    'img[src*="betpark"]','img[src*="betturkey"]','img[src*="melbet"]',
    'img[src*="perabet"]','img[src*="tipobet"]','img[src*="mariobet"]',
    'img[src*="matbet"]','img[src*="tempobet"]','img[src*="superbetin"]',
    'img[src*="vdcasino"]','img[src*="venusbet"]','img[src*="royalbet"]',
    'img[alt*="Casino Royal"]','img[alt*="Casibom"]','img[alt*="Betx"]',
    'img[alt*="Jojobet"]','img[alt*="Mobilbahis"]','img[alt*="HugoBet"]',
    'img[alt*="Hugobet"]','img[alt*="Pusulabet"]','img[alt*="Grandpashabet"]',
    '[class*="hugobet"]','[id*="hugobet"]','[data-advertiser*="hugobet"]'
  ].join(',');
  var HIDE = '{display:none!important;visibility:hidden!important;height:0!important;max-height:0!important;overflow:hidden!important;pointer-events:none!important;}';
  var GAMBLING_HREF = /(casinoroyal|casino-royal|casibom|casinomaxi|meritking|meritbet|multwin|jojobet|betboo|superbahis|mobilbahis|holiganbet|marsbahis|matadorbet|kralbet|sekabet|betpas|rombahis|imajbet|betnano|betebet|betasus|betcup|bets?10\.|\/\/betx[\.\/]|betx\.|iddaa\.|axbet|reklamstore|adbetnetwork|bethub\.io|winaffiliates|artemisaffiliates|canlibahis|canli-bahis|hugobet|pusulabet|grandpashabet|goldenbahis|restbet|baywin|betpark|betlike|betwoon|betturkey|betkanyon|betsaddy|betticket|betkolik|betorder|betzula|betibom|betkom|betist|betcio|betonbet|betpuan|betsul|betvakti|birebin|dinamobet|nakitbahis|perabet|tipobet|mariobet|matbet|tempobet|timebet|superbetin|supertotobet|sportotobet|totobet|vdcasino|venusbet|onwin|piabet|pinbahis|sahabet|safirbet|setrabet|showbet|lunabet|limanbet|kalebet|kulisbet|lordcasino|mrking|paribahis|piramitbet|privebet|probahis|pumabet|raksbet|rexbet|romabet|roxbet|royalbet|slotbar|tarafbet|tulipbet|ultrabet|verabet|vertabet|victorbet|vizebet|vodobet|yakabet|yildizbet|yuubet|zaferbet|zeybett|melbet|1xbet|mostbet|betsson|vavada|joycasino|nesine|bilyoner|misli\.com|tuttur)/i;
  var GAMBLING_TEXT = /(multwin|meritbet|hugobet|pusulabet|grandpashabet|goldenbahis|restbet|baywin|betpark|betlike|betwoon|betturkey|betkanyon|betsaddy|betticket|betkolik|betorder|betzula|betibom|betkom|betist|betcio|betonbet|betpuan|betrikobet|betsul|betvakti|birebin|dinamobet|nakitbahis|perabet|tipobet|mariobet|matbet|tempobet|timebet|superbetin|supertotobet|sportotobet|totobet|vdcasino|venusbet|piabet|pinbahis|sahabet|safirbet|setrabet|showbet|lunabet|limanbet|kalebet|kulisbet|lordcasino|mrking|paribahis|piramitbet|privebet|probahis|pumabet|raksbet|rexbet|romabet|roxbet|royalbet|slotbar|tarafbet|tulipbet|ultrabet|verabet|vertabet|victorbet|vizebet|vodobet|yakabet|yildizbet|yuubet|zaferbet|zeybett|melbet|1xbet|mostbet|betsson|vavada|joycasino|nesine|bilyoner|tuttur|casibom|casinomaxi|meritking|jojobet|betboo|superbahis|mobilbahis|holiganbet|marsbahis|matadorbet|kralbet|sekabet|betpas|rombahis|imajbet|bets10|betx\.|free\s*bet|hoş\s*geldin\s*bonus|hoşgeldin\s*bonus|spor\s*bonus|deneme\s*bonus|çevrimsiz|cevrimsiz|şimdi\s*oyna|canl[iı]\s*bahis)/i;
  // Reklamveren adları değişebildiği için marka listesine ek olarak reklam
  // bağlamındaki kategori ve kampanya dilini tanı.
  var GAMBLING_CATEGORY = /(?:casino|casinos|slot\s*(?:oyun|game|machine)?|sports?\s*book|sports?\s*betting|bahis|iddaa|canl[iı]\s*bahis|kupon|oranlar?|jackpot|free\s*spins?|freebet|free\s*bet|deneme\s*bonus|hoş\s*geldin\s*bonus|hoşgeldin\s*bonus|welcome\s*bonus|çevrimsiz|cevrimsiz|yatırım\s*bonus|deposit\s*bonus|para\s*yatır|cash\s*out)/i;
  var BETTING_BRAND = /\b[a-z0-9-]{3,}bet(?:\d+)?\b/i;
  var AD_CONTEXT_TEXT = /(?:\bad\b|advert|reklam|sponsor|promo|bonus|visit\s+advertiser|reklamveren|çekiliş|cekilis|lottery|raffle)/i;
  var USER_FILTERS = [];
  var ALLOWED_SITES = [];
  function isAdBlockingAllowed(){
    var host = (location.hostname || '').toLowerCase();
    try { if (window.top !== window) host = window.top.location.hostname.toLowerCase(); } catch (e) {
      try { host = new URL(document.referrer).hostname.toLowerCase() || host; } catch (e2) {}
    }
    return !ALLOWED_SITES.some(function(site){ return host === site || host.endsWith('.' + site); });
  }
  if (!isAdBlockingAllowed()) return;
  function hasUserFilter(text){
    var value = (text || '').toString().toLowerCase();
    for (var i = 0; i < USER_FILTERS.length; i++) {
      var filter = (USER_FILTERS[i] || '').toString().toLowerCase();
      if (!filter) continue;
      if (filter.indexOf('*') < 0 && value.indexOf(filter) >= 0) return true;
      if (filter.indexOf('*') >= 0) {
        var pattern = filter.split('*').map(function(part){
          return part.replace(/[.*+?^{}()|[\]\\]/g, '\\$&');
        }).join('.*');
        try { if (new RegExp(pattern).test(value)) return true; } catch (e) {}
      }
    }
    return false;
  }
  function hasGamblingCue(text){
    var value = (text || '').toString().slice(0, 500).toLowerCase();
    return GAMBLING_TEXT.test(value) || GAMBLING_CATEGORY.test(value) ||
      (BETTING_BRAND.test(value) && AD_CONTEXT_TEXT.test(value));
  }
  // Video kaynağı için sıkı bahis kanıtı: yalnızca alan adı etiketi veya yol
  // parçası marka adının kendisi olan URL'ler eşleşir. Sorgu metnindeki
  // rastgele "bet" / marka geçişleri içerik videosunu reklam yapmaz.
  function isGamblingSrc(url){
    if (!url) return false;
    if (hasUserFilter(url)) return true;
    var raw = url.toString();
    try {
      var u = new URL(raw, document.baseURI);
      var host = (u.hostname || '').toLowerCase().replace(/\.$/, '');
      if (host && (/(^|\.)misli\.com$/.test(host) || /(^|\.)bethub\.io$/.test(host))) return true;
      if (host) {
        var labels = host.split('.');
        for (var i = 0; i < labels.length; i++) {
          if (labels[i] && GAMBLING_HREF.test(labels[i] + '.')) return true;
        }
      }
      var path = (u.pathname || '').toLowerCase();
      var parts = path.split(/[^a-z0-9]+/);
      for (var j = 0; j < parts.length; j++) {
        if (parts[j].length >= 3 && GAMBLING_HREF.test(parts[j] + '.')) return true;
      }
    } catch (e) {
      return hasUserFilter(raw) || GAMBLING_HREF.test(raw);
    }
    return false;
  }
  var AD_LIKE = /(reklam|advert|sponsor|promo|banner|bonus|ad-slot|ad_unit|adunit|ad-overlay|preroll|pre-roll|midroll|ima-ad|video-ad|player-ad|(^|[\s_-])ad([\s_-]|$))/i;
  function inject(){
    if (document.getElementById('makay-adhide')) return;
    var s = document.createElement('style');
    s.id = 'makay-adhide';
    s.textContent = CSS + HIDE + '[id^="ts_ad_native_"]:not(:has(video,iframe))' + HIDE +
      'video[data-makay-active-ad]{visibility:hidden!important;pointer-events:none!important}';
    (document.head || document.documentElement).appendChild(s);
  }
  function hideEl(el){
    if (!el || el.getAttribute('data-makay-gamble') === '1') return;
    if (el === document.body || el === document.documentElement) return;
    // İçerik videosu taşıyan kapsayıcı reklam sınıfına benzese bile gizlenmez;
    // aksi halde oynatıcı alanı tamamen kapanır. Doğrulanmış reklam videoları
    // (IMA/VAST veya bahis kaynaklı) istisnadır.
    try {
      var embedded = el.tagName === 'VIDEO' ? el : (el.querySelector ? el.querySelector('video') : null);
      if (embedded &&
          !(embedded.closest && embedded.closest('.ima-ad-container, [data-ad-media="true"]')) &&
          embedded.getAttribute('data-makay-active-ad') === null &&
          !isGamblingSrc(embedded.currentSrc || embedded.src || '')) return;
    } catch (eVideo) {}
    el.setAttribute('data-makay-gamble', '1');
    el.style.setProperty('display', 'none', 'important');
    el.style.setProperty('visibility', 'hidden', 'important');
    el.style.setProperty('pointer-events', 'none', 'important');
    var wrap = el.closest('div, aside, section, li, article, figure');
    // 1b: Atalar kapsayıcıda <video> varsa GİZLENMEZ — sponsor şeridi silinirken
    // oynatıcı container'ı da display:none olup video kayboluyordu.
    if (wrap && wrap !== document.body && wrap.childElementCount <= 5 &&
        !wrap.querySelector('video')) {
      wrap.setAttribute('data-makay-gamble', '1');
      wrap.style.setProperty('display', 'none', 'important');
    }
  }
  // O16: innerText layout flush zorluyordu — textContent + eşleşme sonrası
  // tek seferlik görünürlük doğrulaması (gizli şablon metni içeriği gizlemesin).
  function rendered(el){
    try {
      if (el.offsetParent === null) {
        var st = window.getComputedStyle(el);
        if (st.position !== 'fixed') return false;
      }
      var r = el.getBoundingClientRect();
      return r.width > 2 && r.height > 2 &&
        r.bottom > -8 && r.top < window.innerHeight + 8 &&
        r.right > -8 && r.left < window.innerWidth + 8;
    } catch (e) { return false; }
  }
  function adLikeContainer(el){
    var cur = el;
    for (var depth = 0; cur && depth < 5; depth++) {
      if (cur === document.body || cur === document.documentElement) break;
      var sig = '';
      try { sig = (cur.className && cur.className.toString ? cur.className.toString() : '') + ' ' + (cur.id || '') + ' ' + (cur.getAttribute('aria-label') || ''); } catch (e) {}
      if (AD_LIKE.test(sig)) return cur;
      cur = cur.parentElement;
    }
    return null;
  }
  function collapseBlockedFrames(){
    try {
      var networkAds = document.querySelectorAll('iframe[src],a[href],img[src]');
      for (var j = 0; j < networkAds.length; j++) {
        var ad = networkAds[j];
        var host;
        try { host = new URL(ad.href || ad.src, document.baseURI).hostname; }
        catch (e) { continue; }
        var reportedAd = /^tr\.simplefh\.live\.?$/i.test(host);
        if (!reportedAd && !/(^|\.)tsyndicate\.(com|net)\.?$/i.test(host)) continue;
        if (ad.querySelector('video,iframe')) continue;
        ad.style.setProperty('display', 'none', 'important');
        var slot = ad.closest('[id^="ts_ad_native_"]') ||
          (reportedAd ? adLikeContainer(ad) : null);
        if (slot && !Array.prototype.some.call(slot.querySelectorAll('video,iframe'), function(media){
          return media !== ad;
        })) {
          slot.style.setProperty('display', 'none', 'important');
        }
      }
      var iframes = document.querySelectorAll('iframe');
      for (var i = 0; i < iframes.length; i++) {
        var f = iframes[i];
        var src = (f.getAttribute('src') || '').toLowerCase();
        if (!src) continue;
        if (/doubleclick|googlesyndication|pagead|imasdk|taboola|outbrain|mgid|exoclick|juicyads|propeller|popads|adsterra|reklamstore|hugobet|bahis|casino|iddaa|casibom|betx|jojobet/.test(src)) {
          hideEl(f);
        }
      }
    } catch (e) {}
  }
  function hideGamblingBanners(){
    try {
      var nodes = document.querySelectorAll('a[href], iframe[src], img[src], img[data-src]');
      for (var i = 0; i < nodes.length; i++) {
        var el = nodes[i];
        var href = (el.getAttribute('href') || el.getAttribute('src') || el.getAttribute('data-src') || '');
        if (GAMBLING_HREF.test(href) || hasUserFilter(href)) {
          var box = adLikeContainer(el) || el;
          hideEl(box);
          hideEl(el);
        }
      }
      var boxes = document.querySelectorAll('[class*="reklam"],[id*="reklam"],[class*="advert"],[class*="ad-slot"],[class*="ad-unit"],[class*="adunit"],[class*="ad-container"],[class*="ad-banner"],[class*="sponsor"],[class*="promo"],[class*="banner"],[aria-label*="Reklam"],ins.adsbygoogle');
      for (var j = 0; j < boxes.length; j++) {
        var b = boxes[j];
        if (b.getAttribute('data-makay-gamble') === '1') continue;
        var bt = b.textContent || '';
        if (bt.length > 400) continue;
        var t = (b.getAttribute('aria-label') || b.title || b.alt || '').toLowerCase();
        if (!t) t = bt.slice(0, 300).toLowerCase();
        if ((hasGamblingCue(t) || hasUserFilter(t) || hasUserFilter(bt)) && rendered(b)) hideEl(b);
      }
    } catch (e) {}
  }
  var lastOverlayScan = 0;
  /**
   * Video kapsayıcılarında gezen bahis sponsor bannerı / "Reklam" şeridi.
   * Yalnızca reklam benzeri kapsayıcı + kısa metin eşleşirse gizlenir (içerik korunur).
   */
  function hideGamblingVideoOverlays(){
    var now = new Date().getTime();
    if (now - lastOverlayScan < 1000) return;
    lastOverlayScan = now;
    try {
      var adish = document.querySelectorAll('[class*="reklam"],[id*="reklam"],[class*="advert"],[class*="sponsor"],[class*="promo"],[class*="banner"],[class*="bonus"],[class*="ad-"],[id*="ad-"],[aria-label*="Reklam"],[aria-label*="Sponsorlu"],[aria-label*="Sponsored"]');
      for (var i = 0; i < adish.length; i++) {
        var el = adish[i];
        if (el.tagName === 'VIDEO' || el.getAttribute('data-makay-gamble') === '1') continue;
        if (el.querySelector && el.querySelector('video')) continue;
        var full = el.textContent || '';
        if (!full || full.length > 400) continue;
        if (!hasGamblingCue(full) && !hasUserFilter(full)) continue;
        if (rendered(el)) hideEl(el);
      }
      // Video üstündeki şerit / kart: yalnızca video dışındaki küçük overlay çocukları
      var vids = document.querySelectorAll('video');
      for (var v = 0; v < vids.length; v++) {
        var vid = vids[v];
        var vh = vid.offsetHeight || 0;
        var vr = null;
        try { vr = vid.getBoundingClientRect(); } catch (eVR) {}
        var parent = vid.parentElement;
        for (var depth = 0; parent && depth < 4; depth++) {
          if (parent === document.body || parent === document.documentElement) break;
          var kids = parent.children;
          for (var k = 0; k < kids.length; k++) {
            var kid = kids[k];
            if (kid === vid || kid.contains(vid)) continue;
            if (kid.tagName === 'VIDEO' || (kid.querySelector && kid.querySelector('video'))) continue;
            if (kid.getAttribute('data-makay-gamble') === '1') continue;
            var kt = kid.textContent || '';
            var kl = ((kid.getAttribute('aria-label') || '') + ' ' +
              (kid.getAttribute('title') || '') + ' ' + kt);
            if (!kl.trim() || kl.length > 400 || (!hasGamblingCue(kl) && !hasUserFilter(kl))) continue;
            var h = kid.offsetHeight || 0;
            var pos = '';
            try { pos = window.getComputedStyle(kid).position || ''; } catch (e) {}
            var overlaps = true;
            try {
              if (vr) {
                var kr = kid.getBoundingClientRect();
                overlaps = kr.width > 2 && kr.height > 2 &&
                  kr.left < vr.right && kr.right > vr.left &&
                  kr.top < vr.bottom && kr.bottom > vr.top;
              }
            } catch (eGeo) {}
            if (!overlaps) continue;
            if (pos === 'absolute' || pos === 'fixed' || (vh > 0 && h > 0 && h < vh * 1.3)) {
              hideEl(kid);
            }
          }
          parent = parent.parentElement;
        }
      }
    } catch (e) {}
  }
  inject();

  var SKIP_SEL = [
    '.ytp-ad-skip-button','.ytp-ad-skip-button-modern','.ytp-skip-ad-button',
    '.ytp-ad-skip-button-container','.ytp-ad-skip-button-container button',
    '.ytp-ad-overlay-close-button','.ytp-ad-overlay-close-container',
    'button.ytp-ad-skip-button',
    '.ima-skip-button','.ima-ad-skip','button[class*="ima-skip"]',
    '.vjs-ad-skip','.vjs-skip-button','.jw-skip-button','.jw-skip',
    '[class*="skipAd"]','[class*="skip-ad"]','[id*="skip-ad"]',
    '.ad-skip-button','.skip_ad_button','.e-ad-skip','.ad-skip',
    '.ytp-ad-overlay-close-button',
    'button[aria-label*="Skip ad"]','button[aria-label*="Reklamı"]',
    '[title*="Reklamı atla"]','[aria-label*="Reklamı atla"]',
    '.videoAdUiSkipButton'
  ].join(',');
  var TEXT_SKIP_RE = /^(?:skip(?:\s+this)?\s+ad|skip\s+advertisement|reklamı\s*(?:atla|geç)|reklami\s*(?:atla|gec)|atla)(?:\s*[›>→]+)?$/i;
  var lastTextSkipScan = 0;

  // O15: Reklam yokken tıklama yok — düğme yalnız gerçekten görünür VEYA
  // reklam bağlamındaysa basılır (gizli/kalan DOM düğmelerine saniyede
  // ~8 otomatik tıklama atılıyordu).
  function inAdContext(el){
    try {
      var p = el;
      for (var d = 0; p && d < 5; d++) {
        var cls = '';
        try { cls = (p.className && p.className.baseVal !== undefined) ? p.className.baseVal : (p.className || ''); } catch (eC) {}
        var hay = cls + ' ' + (p.id || '') + ' ' + ((p.getAttribute && p.getAttribute('aria-label')) || '');
        if (/ad-showing|ad-interrupting|ytp-ad|video-ads|ima-|vjs-ad|jw-flag-ads|ad-playing|ad-container|ad-overlay|reklam/i.test(hay)) return true;
        p = p.parentElement || null;
      }
    } catch (e) {}
    return false;
  }

  function clickSkip(){
    var nodes;
    try { nodes = document.querySelectorAll(SKIP_SEL); } catch (eS) { return; }
    for (var i = 0; i < nodes.length; i++) {
      var n = nodes[i];
      try {
        if (!rendered(n)) continue;
        if (!inAdContext(n) || n.disabled || n.getAttribute('aria-disabled') === 'true') continue;
        n.click();
        return true;
      } catch (e) {}
    }
    // Birçok mobil oynatıcı atlama kontrolünü sınıfsız bir metin kapsayıcısı
    // olarak üretir (ör. “Skip Ad ›”). Sadece görünür, tam eşleşen ve tıklanabilir
    // kontrole bas; sayfadaki genel bağlantılara dokunma.
    var now = new Date().getTime();
    if (now - lastTextSkipScan < 400) return false;
    lastTextSkipScan = now;
    try {
      var candidates = document.querySelectorAll('button,[role="button"],a,[onclick],[tabindex],div,span');
      for (var j = 0; j < candidates.length; j++) {
        var candidate = candidates[j];
        if (!rendered(candidate)) continue;
        var label = (candidate.getAttribute('aria-label') || candidate.getAttribute('title') || candidate.textContent || '')
          .replace(/\s+/g, ' ').trim();
        if (label.length > 40 || !TEXT_SKIP_RE.test(label)) continue;
        var target = null;
        for (var depth = 0, parent = candidate; parent && depth < 4; depth++, parent = parent.parentElement) {
          var parentLabel = (parent.getAttribute('aria-label') || parent.getAttribute('title') || parent.textContent || '')
            .replace(/\s+/g, ' ').trim();
          if (parentLabel.length > 40 || !TEXT_SKIP_RE.test(parentLabel)) break;
          var clickable = /^(BUTTON|A)$/.test(parent.tagName) || parent.getAttribute('role') === 'button' ||
            parent.hasAttribute('onclick') || parent.hasAttribute('tabindex') ||
            window.getComputedStyle(parent).cursor === 'pointer';
          if (clickable && rendered(parent) && !parent.disabled && parent.getAttribute('aria-disabled') !== 'true') {
            target = parent;
            break;
          }
        }
        if (!target) continue;
        target.click();
        return true;
      }
    } catch (eText) {}
    return false;
  }

  // O16: Tam DOM taraması her 120 ms tik'te değil — 2000 ms'de bir.
  // 2: Klavye/jank şikayeti — yazarken DOM tarama yükü 800→2000 ms'e düşürüldü.
  var lastHeavySweep = 0;
  function heavySweep(force){
    var now = new Date().getTime();
    if (!force && now - lastHeavySweep < 2000) return;
    lastHeavySweep = now;
    inject();
    collapseBlockedFrames();
    hideGamblingBanners();
    hideGamblingVideoOverlays();
  }

  var AD_MEDIA = '.ima-ad-container video,video[data-ad-media="true"]';
  function isPlaying(video){
    return !video.paused && !video.ended && video.readyState >= 1;
  }
  function findSeparateAdVideo(){
    // Ayrı bir reklam videosu varsa içerik videosunu ileri sarma.
    var separate = document.querySelectorAll(AD_MEDIA);
    for (var i = 0; i < separate.length; i++) {
      if (isPlaying(separate[i])) return separate[i];
    }
    return null;
  }

  // Bazı siteler bahis sponsorunu IMA/VAST sınıfı eklemeden ana video
  // oynatıcısında gösteriyor. Oynatıcıya bitişik, kısa ve bahis markası içeren
  // sponsor katmanını reklam olarak tanı; sayfanın genel metnini tarama.
  function findGamblingAdVideo(){
    try {
      var vids = document.querySelectorAll('video');
      for (var i = 0; i < vids.length; i++) {
        var v = vids[i];
        if (!rendered(v)) continue;
        if (!v.paused && !v.ended && isGamblingSrc(v.currentSrc || v.src || '')) return v;
        var p = v.parentElement;
        for (var d = 0; p && d < 4; d++, p = p.parentElement) {
          if (p === document.body || p === document.documentElement) break;
          var nodes = p.querySelectorAll('[class*="reklam"],[class*="advert"],[class*="sponsor"],[class*="promo"],[class*="banner"],[aria-label],[title]');
          for (var n = 0; n < nodes.length; n++) {
            var el = nodes[n];
            if (el.contains(v) || el.querySelector('video,iframe') || !rendered(el)) continue;
            var label = ((el.getAttribute('aria-label') || '') + ' ' +
              (el.getAttribute('title') || '') + ' ' +
              (el.textContent || ''));
            var link = el.closest('a[href]') || el.querySelector('a[href]');
            var linkHref = link ? link.href : '';
            if (!isGamblingSrc(linkHref) &&
                (label.length > 400 || (!hasGamblingCue(label) && !hasUserFilter(label)))) continue;
            var position = window.getComputedStyle(el).position;
            if (position !== 'absolute' && position !== 'fixed') continue;
            var overlay = el.getBoundingClientRect();
            var video = v.getBoundingClientRect();
            if (overlay.left < video.right && overlay.right > video.left &&
                overlay.top < video.bottom && overlay.bottom > video.top) {
              // Katman gerçek videonun üstünde de görünebilir. Yalnız katmanı kapat.
              el.style.setProperty('display', 'none', 'important');
            }
          }
        }
      }
    } catch (e) {}
    return null;
  }

    // Kısa üçüncü taraf videolar (özellikle 3-5 sn bahis pre-roll'ları) için
    // son çare. Yalnızca 12 sn altındaki VE kaynak URL'si bahis kanıtı taşıyan
    // klipleri kapsar; kanıtsız kısa içerik videoları oynatılmaya devam eder.
    var SHORT_AD_MAX = 12;
  function isForeignFrame(){
    try { return window.top !== window && window.top.location.hostname !== location.hostname; }
    catch (e) { return true; }
  }
  function sameSite(host){
    var h = (location.hostname || '').toLowerCase();
    return !h || host === h || host.endsWith('.' + h) || h.endsWith('.' + host);
  }
  function findShortAdVideo(){
    try {
      var foreign = isForeignFrame();
      var vids = document.querySelectorAll('video');
      for (var i = 0; i < vids.length; i++) {
        var v = vids[i];
        if (!isPlaying(v) || !(v.duration > 0 && v.duration <= SHORT_AD_MAX)) continue;
        var src = v.currentSrc || v.src || '';
        if (!foreign) {
          var host = '';
          try { host = new URL(src, document.baseURI).hostname.toLowerCase(); } catch (e) {}
          if (!host || sameSite(host)) continue;
        }
        if (!isGamblingSrc(src)) continue;
        return v;
      }
    } catch (e) {}
    return null;
  }

  var accelerated = null;
  var concealed = null;
  function restoreConcealed(){
    if (!concealed) return;
    concealed.video.removeAttribute('data-makay-active-ad');
    concealed = null;
  }
  function trySkip(){
    try {
      var playerAd = findSeparateAdVideo();
      var v = playerAd || findGamblingAdVideo() || findShortAdVideo();
      var vSource = v ? (v.currentSrc || v.src || '') : '';
      if (concealed && (!playerAd || concealed.video !== playerAd ||
          concealed.source !== (playerAd.currentSrc || playerAd.src || ''))) {
        restoreConcealed();
      }
      if (accelerated && (!v || accelerated.video !== v || accelerated.source !== vSource)) {
        try {
          if (accelerated.video.playbackRate >= 8) accelerated.video.playbackRate = accelerated.rate;
          if (accelerated.video.muted === true) accelerated.video.muted = accelerated.muted;
        } catch (eRestore) {}
        accelerated = null;
      }
      var source = v ? vSource : null;
      var skipped = clickSkip();
      heavySweep(false);
      if (skipped || !v || !v.isConnected || !isPlaying(v) || (v.currentSrc || v.src || '') !== source) return;
      if (v === playerAd && !concealed) {
        v.setAttribute('data-makay-active-ad', '');
        concealed = {video: v, source: source};
      }
      if (v.duration && isFinite(v.duration) && v.duration > 0 && v.duration < 180) {
        try {
          if (v.currentTime < v.duration - 0.15) {
            try { v.fastSeek(Math.max(0, v.duration - 0.05)); }
            catch (seekError) { v.currentTime = Math.max(0, v.duration - 0.05); }
          }
        } catch(e){}
      }
      try {
        if (!accelerated && !v.paused && !v.ended && v.playbackRate < 8) {
          var rate = v.playbackRate;
          v.playbackRate = 16;
          var muted = v.muted;
          v.muted = true;
          accelerated = {video: v, source: source, rate: rate, muted: muted};
        }
      } catch(e){}
    } catch(e){}
  }
  // Ad skip controls can appear between the old 400 ms polling ticks.
  setInterval(trySkip, window === window.top ? 120 : 350);
  document.addEventListener('loadeddata', trySkip, true);
  document.addEventListener('playing', trySkip, true);
  document.addEventListener('loadstart', function(e){
    if (concealed && concealed.video === e.target) restoreConcealed();
  }, true);
})();
"""
}
