package com.makay.browser.browser

object VideoDetectScript {
    const val EXTRACT = """
(function(){
  function abs(u){
    try { return new URL(u, location.href).href; } catch(e){ return u; }
  }
  var v = document.querySelector('video');
  if(!v) return JSON.stringify({ok:false, reason:'no_video'});
  var src = v.currentSrc || v.src || '';
  if(!src){
    var s = v.querySelector('source');
    if(s) src = s.src || '';
  }
  if(!src) return JSON.stringify({ok:false, reason:'no_src'});
  src = abs(src);
  if(src.indexOf('blob:')===0) return JSON.stringify({ok:false, reason:'blob'});
  return JSON.stringify({ok:true, src:src, title:document.title||'', currentTime:v.currentTime||0});
})();
"""
}
