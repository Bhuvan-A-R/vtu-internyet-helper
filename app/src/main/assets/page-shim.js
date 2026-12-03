(function () {
  if (window.__vtuShimReady) { window.__vtuSetStore(__STORE__); return; }
  window.__vtuShimReady = true;
  var store = __STORE__;
  var listeners = [];
  var ICON = 'data:image/png;base64,__ICON__';
  window.__vtuSetStore = function (s) { store = s; };
  window.__vtuDispatch = function (m) {
    listeners.forEach(function (f) { try { f(m); } catch (e) { console.error(e); } });
  };
  function pick(keys) {
    var o = {};
    if (keys == null) { for (var k in store) o[k] = store[k]; return o; }
    if (typeof keys === 'string') keys = [keys];
    if (Array.isArray(keys)) keys.forEach(function (k) { if (k in store) o[k] = store[k]; });
    else Object.keys(keys).forEach(function (k) { o[k] = (k in store) ? store[k] : keys[k]; });
    return o;
  }
  window.chrome = {
    runtime: {
      id: 'vtu-internyet-helper-android',
      getURL: function () { return ICON; },
      getManifest: function () { return { version: '1.5.1' }; },
      onMessage: { addListener: function (f) { listeners.push(f); } }
    },
    storage: { local: {
      get: function (keys, cb) { var r = pick(keys); if (cb) { cb(r); return; } return Promise.resolve(r); },
      set: function (obj, cb) {
        for (var k in obj) store[k] = obj[k];
        if ('pendingExport' in obj && window.AndroidPage) window.AndroidPage.setPending(!!obj.pendingExport);
        if (cb) cb();
        return Promise.resolve();
      }
    } }
  };
})();
