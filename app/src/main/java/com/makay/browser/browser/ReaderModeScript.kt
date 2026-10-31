package com.makay.browser.browser

object ReaderModeScript {
    const val EXTRACT = """
(function(){
  try {
    var article = document.querySelector('article') || document.querySelector('main') || document.body;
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

object VideoAssistantScript {
    const val ENABLE = """
(function(){
  if (window.__makayVideoAssist) return;
  window.__makayVideoAssist = true;
  var btn = document.createElement('div');
  btn.id = 'makay-va';
  btn.textContent = '▶';
  btn.style.cssText = 'position:fixed;right:16px;bottom:88px;z-index:2147483647;width:44px;height:44px;border-radius:22px;background:#3F8CFF;color:#fff;display:flex;align-items:center;justify-content:center;font-size:18px;box-shadow:0 4px 12px rgba(0,0,0,.35);';
  btn.onclick = function(){
    var v = document.querySelector('video');
    if(!v){ alert('Video bulunamadı'); return; }
    if (v.requestFullscreen) v.requestFullscreen();
    else if (v.webkitEnterFullscreen) v.webkitEnterFullscreen();
  };
  document.documentElement.appendChild(btn);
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
