package com.makay.browser.browser

/** Video oynatma durumu + Samsung tarzı pratik yardımcılar (köprüye bildirir). */
object VideoPlaybackScript {
    const val ENABLE = """
(function(){
  if (window.__makayVideoPlayback) return;
  window.__makayVideoPlayback = true;
  function notify(state){
    try { if (window.MakayBridge && MakayBridge.onVideoPlayback) MakayBridge.onVideoPlayback(state); } catch(e){}
  }
  function bind(v){
    if (!v || v.__makayBound) return;
    v.__makayBound = true;
    v.addEventListener('play', function(){ notify('play'); }, true);
    v.addEventListener('playing', function(){ notify('play'); }, true);
    v.addEventListener('pause', function(){ notify('pause'); }, true);
    v.addEventListener('ended', function(){ notify('pause'); }, true);
    v.addEventListener('webkitbeginfullscreen', function(){ notify('fs'); }, true);
    v.addEventListener('webkitendfullscreen', function(){ notify('pause'); }, true);
  }
  function scan(){
    var list = document.querySelectorAll('video');
    for (var i=0;i<list.length;i++) bind(list[i]);
    var any = false;
    for (var j=0;j<list.length;j++){
      if (list[j] && !list[j].paused && list[j].readyState > 1) { any = true; break; }
    }
    notify(any ? 'play' : 'pause');
  }
  scan();
  document.addEventListener('play', function(e){
    if (e.target && e.target.tagName === 'VIDEO') { bind(e.target); notify('play'); }
  }, true);
  try {
    new MutationObserver(scan).observe(document.documentElement,{childList:true,subtree:true});
  } catch(e) {}
  setInterval(scan, 2500);
})();
"""
}
