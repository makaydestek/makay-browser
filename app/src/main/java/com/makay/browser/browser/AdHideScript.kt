package com.makay.browser.browser

/**
 * Sayfa içi sponsor / reklam video engeli (Samsung-benzeri agresif skip).
 * Not: Skip düğmesini gizlememek için `.ytp-ad-module` CSS ile kapatılmaz;
 * bunun yerine seek + skip tıklama kullanılır.
 */
object AdHideScript {
    const val ENABLE = """
(function(){
  if (window.__makayAdHide) return;
  window.__makayAdHide = true;
  var CSS = [
    'iframe[src*="doubleclick"]','iframe[src*="googlesyndication"]','iframe[src*="pagead"]',
    'iframe[src*="imasdk"]','iframe[id*="google_ads"]','iframe[name*="google_ads"]',
    'div[id*="google_ads"]','div[class*="google-auto-placed"]',
    'div[class*="adsbygoogle"]','ins.adsbygoogle',
    'div[data-ad-client]','div[data-google-query-id]',
    'div[class*="sponsored-content"]','div[class*="SponsoredContent"]',
    'div[id*="taboola"]','div[id*="outbrain"]','div[class*="taboola"]',
    'div[class*="outbrain"]','div[class*="ad-container"]',
    'div[class*="video-ad-container"]','div[class*="preroll-ad"]',
    'ytd-ad-slot-renderer','ytd-player-legacy-desktop-watch-ads-renderer',
    'ytd-in-feed-ad-layout-renderer','ytd-action-companion-ad-renderer',
    'ytd-display-ad-renderer','ytd-promoted-sparkles-web-renderer',
    'ytd-engagement-panel-section-list-renderer[target-id="engagement-panel-ads"]',
    '.ytp-ad-overlay-container','.ytp-ad-image-overlay','.ytp-ad-text-overlay',
    '.ytp-ad-progress-list',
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

  function clickAll(sel){
    var nodes = document.querySelectorAll(sel);
    for (var i=0;i<nodes.length;i++){
      try { nodes[i].click(); } catch(e){}
    }
  }

  function trySkip(){
    try {
      inject();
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
      // Kısa pre-roll/mid-roll: sona sar → içerik videosuna geç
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
