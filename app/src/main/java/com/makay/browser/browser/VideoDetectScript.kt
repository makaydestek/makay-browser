package com.makay.browser.browser

object VideoDetectScript {
    const val EXTRACT = """
(function(){
  function abs(u){
    try { return new URL(u, location.href).href; } catch(e){ return u; }
  }
  // D10: Her zaman DOM'daki İLK videoyu almak yerine oynayan / büyük / kaynaklı
  // video seçilir (arka plandaki küçük yer tutucu video önceliği ele geçiriyordu).
  function srcOf(v){
    var s = (v && (v.currentSrc || v.src)) || '';
    if (!s) {
      var srcEl = v && v.querySelector ? v.querySelector('source') : null;
      if (srcEl) s = srcEl.src || '';
    }
    return s;
  }
  function score(v){
    var r = v.getBoundingClientRect();
    var area = (r.width || v.offsetWidth || 0) * (r.height || v.offsetHeight || 0);
    var s = area;
    if (!v.paused && v.readyState > 0) s += 1e9;
    if (v.readyState >= 2) s += 1e6;
    if (srcOf(v)) s += 1e5;
    return s;
  }
  var list = document.querySelectorAll('video');
  if (!list.length) return JSON.stringify({ok:false, reason:'no_video'});
  var vids = Array.prototype.slice.call(list);
  vids.sort(function(a, b){ return score(b) - score(a); });
  var picked = null, src = '';
  for (var i = 0; i < vids.length; i++){
    var cand = srcOf(vids[i]);
    if (!cand) continue;
    cand = abs(cand);
    if (cand.indexOf('blob:') === 0) continue;
    picked = vids[i];
    src = cand;
    break;
  }
  if (!picked) return JSON.stringify({ok:false, reason:'no_src'});
  return JSON.stringify({ok:true, src:src, title:document.title||'', currentTime:picked.currentTime||0});
})();
"""
}
