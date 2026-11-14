package com.makay.browser.browser

object ReaderModeScript {
    const val EXTRACT = """
(function(){
  try {
    // D11: İlk <article>'a körü güvenilmiyor — adaylardan metni en zengin olan
    // seçilir; hiçbiri yeterli değilse tüm sayfaya düşülür.
    var best = null, bestLen = 0;
    var nodes = document.querySelectorAll('article, main, [role="main"], .post-content, .article-content, .entry-content');
    for (var i = 0; i < nodes.length; i++) {
      var n = nodes[i];
      var t = '';
      try { t = (n.innerText || '').trim(); } catch (eT) { t = ''; }
      if (t.length > bestLen) { bestLen = t.length; best = n; }
    }
    var article = (best && bestLen >= 400) ? best :
      (document.querySelector('article') || document.querySelector('main') || document.body);
    var title = document.title || '';
    var text = (article.innerText || '').trim();
    if (text.length > 80000) text = text.substring(0, 80000);
    return JSON.stringify({title:title, text:text, url:location.href});
  } catch(e) { return JSON.stringify({title:document.title||'', text:'', url:location.href}); }
})();
"""

    fun wrapHtml(title: String, body: String): String {
        val escapedTitle = title.replace("<", "&lt;")
        val paragraphs = body.split("\n").filter { it.isNotBlank() }
            .joinToString("") { "<p>${it.replace("<", "&lt;")}</p>" }
        return """
            <!DOCTYPE html><html><head><meta charset="utf-8"/>
            <meta name="viewport" content="width=device-width, initial-scale=1"/>
            <style>
              body{font-family:Georgia,serif;padding:20px;line-height:1.65;max-width:720px;margin:auto;
              background:#111;color:#f2f2f7;}
              h1{font-size:1.6rem;margin-bottom:1rem;}
              p{margin:0 0 1rem;}
            </style></head><body>
            <h1>$escapedTitle</h1>$paragraphs
            </body></html>
        """.trimIndent()
    }
}

/**
 * Yalnızca sayfada gerçek video varken ▶ düğmesi gösterir.
 * Video yoksa gizli — "Video bulunamadı" uyarısı yok.
 */
object VideoAssistantScript {
    const val ENABLE = """
(function(){
  if (window.__makayVideoAssist) return;
  window.__makayVideoAssist = true;
  var btn = null;
  function ensureBtn(){
    if (btn) return btn;
    btn = document.createElement('div');
    btn.id = 'makay-va';
    btn.setAttribute('aria-label','Video');
    btn.textContent = '▶';
    btn.style.cssText = 'position:fixed;right:16px;bottom:88px;z-index:2147483647;width:44px;height:44px;border-radius:22px;background:#3F8CFF;color:#fff;display:none;align-items:center;justify-content:center;font-size:18px;box-shadow:0 4px 12px rgba(0,0,0,.35);';
    btn.onclick = function(ev){
      ev.stopPropagation();
      var v = document.querySelector('video');
      if(!v){ sync(); return; }
      try {
        if (v.requestFullscreen) v.requestFullscreen();
        else if (v.webkitEnterFullscreen) v.webkitEnterFullscreen();
        else v.play();
      } catch(e) {}
    };
    (document.documentElement||document.body).appendChild(btn);
    return btn;
  }
  function hasVisibleVideo(){
    var list = document.querySelectorAll('video');
    for (var i=0;i<list.length;i++){
      var v = list[i];
      if (!v) continue;
      var r = v.getBoundingClientRect();
      if (r.width >= 40 && r.height >= 40) return true;
      // Görünmeyen fakat gerçekten oynayan video da geçerli (sticky/tam ekran)
      if (!v.paused && v.readyState > 0) return true;
    }
    return false;
  }
  function sync(){
    if (hasVisibleVideo()) {
      ensureBtn().style.display = 'flex';
    } else if (btn) {
      btn.style.display = 'none';
    }
  }
  // D15: MutationObserver throttle'sızdı — yoğun DOM'da her mutasyonda tam
  // tarama çalışıp kaydırmayı takılıyordu (300 ms'de en fazla bir tarama).
  var syncPending = false;
  function scheduleSync(){
    if (syncPending) return;
    syncPending = true;
    setTimeout(function(){ syncPending = false; sync(); }, 300);
  }
  sync();
  try {
    new MutationObserver(scheduleSync).observe(document.documentElement,{childList:true,subtree:true});
  } catch(e) {}
  setInterval(sync, 2000);
})();
"""
}

object ForceDarkScript {
    const val ENABLE = """
(function(){
  var s=document.getElementById('makay-force-dark');
  if(s) return;
  s=document.createElement('style'); s.id='makay-force-dark';
  s.textContent='html,body{background:#111!important;color:#eee!important;}img,video{opacity:.9}a{color:#8ab4ff!important}';
  document.documentElement.appendChild(s);
})();
"""
}
