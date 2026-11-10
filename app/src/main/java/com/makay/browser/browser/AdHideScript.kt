package com.makay.browser.browser

/**
 * Kozmetik + video skip katmanı (uBlock Origin: network first, cosmetic second).
 * Ağda kesilemeyen yer tutucuları / native sponsorları gizler; düşük CSS kuralı sayısı.
 */
object AdHideScript {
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
    'div[class*="ad-container"]',
    /* --- YouTube --- */
    'ytd-ad-slot-renderer','ytd-player-legacy-desktop-watch-ads-renderer',
    'ytd-in-feed-ad-layout-renderer','ytd-action-companion-ad-renderer',
    'ytd-display-ad-renderer','ytd-promoted-sparkles-web-renderer',
    'ytd-promoted-video-renderer','ytd-ad-slot-renderer',
    'ytd-engagement-panel-section-list-renderer[target-id="engagement-panel-ads"]',
    '.ytp-ad-overlay-container','.ytp-ad-image-overlay','.ytp-ad-text-overlay',
    '.ytp-ad-progress-list',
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
    'a[href*="casinoroyal"]','a[href*="casino-royal"]','a[href*="casibom"]',
    'a[href*="betx."]','a[href*="//betx"]','a[href*="jojobet"]',
    'a[href*="mobilbahis"]','a[href*="meritking"]','a[href*="casinomaxi"]',
    'a[href*="bets10."]','a[href*="holiganbet"]','a[href*="marsbahis"]',
    'a[href*="superbahis"]','a[href*="betboo"]','a[href*="betnano"]','a[href*="betasus"]',
    'a[href*="matadorbet"]','a[href*="kralbet"]','a[href*="sekabet"]','a[href*="imajbet"]',
    'a[href*="reklamstore"]','a[href*="adbetnetwork"]','a[href*="winaffiliates"]',
    'a[href*="artemisaffiliates"]','a[href*="bethub.io"]',
    'img[src*="casibom"]','img[src*="casinoroyal"]','img[src*="jojobet"]',
    'img[src*="mobilbahis"]','img[src*="meritking"]','img[alt*="Casino Royal"]',
    'img[alt*="Casibom"]','img[alt*="Betx"]','img[alt*="Jojobet"]','img[alt*="Mobilbahis"]'
  ].join(',');
  var GAMBLING_HREF = /(casinoroyal|casino-royal|casibom|casinomaxi|meritking|jojobet|betboo|superbahis|mobilbahis|holiganbet|marsbahis|matadorbet|kralbet|sekabet|betpas|rombahis|imajbet|betnano|betebet|betasus|betcup|bets?10\.|\/\/betx[\.\/]|betx\.|iddaa\.|axbet|reklamstore|adbetnetwork|bethub\.io|winaffiliates|artemisaffiliates|canlibahis|canli-bahis)/i;
  function inject(){
    if (document.getElementById('makay-adhide')) return;
    var s = document.createElement('style');
    s.id = 'makay-adhide';
    s.textContent = CSS + '{display:none!important;visibility:hidden!important;height:0!important;max-height:0!important;overflow:hidden!important;pointer-events:none!important;}';
    (document.head || document.documentElement).appendChild(s);
  }
  function hideEl(el){
    if (!el || el.getAttribute('data-makay-gamble') === '1') return;
    el.setAttribute('data-makay-gamble', '1');
    el.style.setProperty('display', 'none', 'important');
    el.style.setProperty('visibility', 'hidden', 'important');
    el.style.setProperty('pointer-events', 'none', 'important');
    var wrap = el.closest('div, aside, section, li, article, figure');
    if (wrap && wrap !== document.body && wrap.childElementCount <= 5) {
      wrap.style.setProperty('display', 'none', 'important');
    }
  }
  function collapseBlockedFrames(){
    try {
      var iframes = document.querySelectorAll('iframe');
      for (var i = 0; i < iframes.length; i++) {
        var f = iframes[i];
        var src = (f.getAttribute('src') || '').toLowerCase();
        if (!src) continue;
        if (/doubleclick|googlesyndication|pagead|imasdk|taboola|outbrain|mgid|exoclick|juicyads|propeller|popads|adsterra|reklamstore|bahis|casino|iddaa|casibom|betx|jojobet/.test(src)) {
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
        if (GAMBLING_HREF.test(href)) hideEl(el);
      }
      var boxes = document.querySelectorAll('[class*="ad"],[id*="ad"],[class*="banner"],[id*="banner"],[class*="sponsor"],[class*="promo"],ins.adsbygoogle');
      for (var j = 0; j < boxes.length; j++) {
        var box = boxes[j];
        if (box.getAttribute('data-makay-gamble') === '1') continue;
        var t = (box.getAttribute('aria-label') || box.title || box.alt || '').toLowerCase();
        if (!t) t = (box.innerText || '').slice(0, 160).toLowerCase();
        if (/(casino\s*royal|casibom|betx|jojobet|mobil\s*bahis|meritking|holiganbet|marsbahis|canl[iı]\s*bahis|iddaa\s*bet|bets?\s*10)/i.test(t)) {
          hideEl(box);
        }
      }
    } catch (e) {}
  }
  inject();
  collapseBlockedFrames();
  hideGamblingBanners();
  document.addEventListener('DOMContentLoaded', function(){
    inject(); collapseBlockedFrames(); hideGamblingBanners();
  }, {once:true});

  function clickAll(sel){
    var nodes = document.querySelectorAll(sel);
    for (var i=0;i<nodes.length;i++){
      try { nodes[i].click(); } catch(e){}
    }
  }

  function trySkip(){
    try {
      inject();
      collapseBlockedFrames();
      hideGamblingBanners();
      clickAll([
        '.ytp-ad-skip-button','.ytp-ad-skip-button-modern','.ytp-skip-ad-button',
        '.ytp-ad-skip-button-container','.ytp-ad-skip-button-container button',
        '.ytp-ad-overlay-close-button','.ytp-ad-overlay-close-container',
        'button.ytp-ad-skip-button','button[class*="skip-button"]',
        'button[aria-label*="Skip"]','button[aria-label*="Atla"]',
        'button[aria-label*="Skip ad"]','button[aria-label*="Reklamı"]',
        '.videoAdUiSkipButton','.skip-button','.ad-skip'
      ].join(','));

      var adShowing = !!(
        document.querySelector('.ad-showing') ||
        document.querySelector('.ad-interrupting') ||
        document.querySelector('.ytp-ad-player-overlay') ||
        document.querySelector('.ytp-ad-preview-container') ||
        document.querySelector('div.video-ads') ||
        document.querySelector('.html5-video-player.ad-showing')
      );
      var v = document.querySelector('video.html5-main-video') ||
              document.querySelector('.html5-video-container video') ||
              document.querySelector('video');
      if (!adShowing) {
        if (v) { try { if (v.playbackRate > 2) v.playbackRate = 1; } catch(e){} }
        return;
      }
      if (!v) return;
      try { v.muted = true; } catch(e){}
      if (v.duration && isFinite(v.duration) && v.duration > 0 && v.duration < 180) {
        try {
          if (v.currentTime < v.duration - 0.15) v.currentTime = Math.max(0, v.duration - 0.05);
        } catch(e){}
      }
      try { if (v.playbackRate < 8) v.playbackRate = 16; } catch(e){}
    } catch(e){}
  }
  setInterval(trySkip, 400);
  document.addEventListener('loadeddata', trySkip, true);
  document.addEventListener('playing', trySkip, true);
})();
"""
}
