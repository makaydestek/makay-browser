package com.makay.browser.browser

/** Sayfa içi sponsor / reklam video kutularını gizler (CSS + MutationObserver hafif). */
object AdHideScript {
    const val ENABLE = """
(function(){
  if (window.__makayAdHide) return;
  window.__makayAdHide = true;
  var CSS = [
    'iframe[src*="doubleclick"]','iframe[src*="googlesyndication"]','iframe[src*="pagead"]',
    'iframe[id*="google_ads"]','iframe[name*="google_ads"]',
    'div[id*="google_ads"]','div[class*="google-auto-placed"]',
    'div[class*="adsbygoogle"]','ins.adsbygoogle',
    'div[data-ad]','div[data-ad-client]','div[data-google-query-id]',
    'div[class*="sponsored"]','div[class*="Sponsored"]',
    'div[class*="sponsor-"]','aside[class*="ad-"]',
    'div[id*="taboola"]','div[id*="outbrain"]','div[class*="taboola"]',
    'div[class*="outbrain"]','div[class*="ad-container"]',
    'div[class*="video-ad"]','div[class*="preroll"]','div[class*="ad__"]',
    'ytd-ad-slot-renderer','ytd-player-legacy-desktop-watch-ads-renderer',
    'ytd-in-feed-ad-layout-renderer','ytd-action-companion-ad-renderer',
    '.ytp-ad-module','.ytp-ad-player-overlay','.ytp-ad-overlay-container',
    'div[aria-label*="Reklam"]','div[aria-label*="Advertisement"]',
    'div[aria-label*="Sponsored"]'
  ].join(',');
  function inject(){
    if (document.getElementById('makay-adhide')) return;
    var s = document.createElement('style');
    s.id = 'makay-adhide';
    s.textContent = CSS + '{display:none!important;visibility:hidden!important;height:0!important;max-height:0!important;overflow:hidden!important;pointer-events:none!important;}';
    (document.head || document.documentElement).appendChild(s);
  }
  inject();
  document.addEventListener('DOMContentLoaded', inject, {once:true});
  function trySkip(){
    try {
      var sels = [
        '.ytp-ad-skip-button','.ytp-ad-skip-button-modern','.ytp-skip-ad-button',
        'button.ytp-ad-skip-button-container','.ytp-ad-overlay-close-button',
        'button[aria-label*="Skip"]','button[aria-label*="Atla"]'
      ];
      for (var i=0;i<sels.length;i++){
        var el = document.querySelector(sels[i]);
        if (el) { el.click(); break; }
      }
      var ad = document.querySelector('.ad-showing, .ytp-ad-player-overlay');
      if (ad) {
        var v = document.querySelector('video.html5-main-video, video');
        if (v && v.duration && isFinite(v.duration) && v.currentTime < v.duration - 0.4) {
          try { v.currentTime = Math.max(v.duration - 0.2, 0); } catch(e){}
        }
      }
    } catch(e){}
  }
  setInterval(trySkip, 900);
})();
"""
}
