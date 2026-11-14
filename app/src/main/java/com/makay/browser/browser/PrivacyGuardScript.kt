package com.makay.browser.browser

/**
 * Arka plan gizlilik yardımcıları (Samsung Internet / KVKK odaklı minimizasyon).
 * Referrer politikası: çapraz site sızıntısını azaltır.
 */
object PrivacyGuardScript {
    const val ENABLE = """
(function(){
  if (window.__makayPrivacyGuard) return;
  window.__makayPrivacyGuard = true;
  try {
    var head = document.head || document.documentElement;
    // D13: Sitenin kendi referrer politikası varsa EZİLMEZ (ör. no-referrer
    // kuran site daha sıkı koruma istiyor; ilk meta kazanır).
    if (head && !document.querySelector('meta[name="referrer"]')) {
      var m = document.createElement('meta');
      m.setAttribute('name', 'referrer');
      m.setAttribute('content', 'strict-origin-when-cross-origin');
      m.setAttribute('data-makay', '1');
      head.insertBefore(m, head.firstChild);
    }
  } catch (e) {}
})();
"""
}
