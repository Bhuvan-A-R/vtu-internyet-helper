(function () {
  var B = window.AndroidPopup;
  function load() { try { return JSON.parse(B.storageGet() || '{}'); } catch (e) { return {}; } }
  function pick(keys) {
    var s = load(), o = {};
    if (keys == null) return s;
    if (typeof keys === 'string') keys = [keys];
    if (Array.isArray(keys)) keys.forEach(function (k) { if (k in s) o[k] = s[k]; });
    else Object.keys(keys).forEach(function (k) { o[k] = (k in s) ? s[k] : keys[k]; });
    return o;
  }
  function closeSoon(ms) { setTimeout(function () { B.close(); }, ms); }
  window.chrome = {
    runtime: { getManifest: function () { return { version: String(B.appVersion()).replace(/^v/, '') }; } },
    storage: { local: {
      get: function (keys, cb) { var r = pick(keys); if (cb) { cb(r); return; } return Promise.resolve(r); },
      set: function (obj, cb) { B.storageSet(JSON.stringify(obj)); if (cb) cb(); return Promise.resolve(); }
    } },
    tabs: {
      query: function (q, cb) { var r = [{ id: 1, url: B.getUrl() }]; if (cb) { cb(r); return; } return Promise.resolve(r); },
      update: function (id, props) { if (props && props.url) { B.loadUrl(props.url); closeSoon(600); } return Promise.resolve({}); },
      sendMessage: function (id, msg) {
        B.sendToPage(JSON.stringify(msg));
        if (msg && (msg.type === 'EXPORT' || msg.type === 'FILL_LOGIN')) closeSoon(600);
        return Promise.resolve(true);
      }
    },
    scripting: { executeScript: function () { return Promise.resolve([]); } }
  };
  var os = document.getElementById('openSettings');
  if (os) os.onclick = function () { B.openSettings(); };
})();
