(() => {
  if (window.__vtuHelperLoaded) return;
  window.__vtuHelperLoaded = true;

  const sleep = ms => new Promise(r => setTimeout(r, ms));
  // false once the extension was reloaded/removed while this page stayed open
  const alive = () => { try { return !!(chrome.runtime && chrome.runtime.id); } catch (e) { return false; } };
  let running = false;

  /* ---------- tiny on-page progress box ---------- */
  function toast(msg, ttl) {
    let el = document.getElementById('__vtu_helper_toast');
    if (!el) {
      el = document.createElement('div');
      el.id = '__vtu_helper_toast';
      el.style.cssText = 'position:fixed;right:16px;bottom:16px;z-index:2147483647;background:#0c5424;color:#fff;padding:10px 14px;border-radius:8px;font:13px system-ui,sans-serif;box-shadow:0 4px 14px rgba(0,0,0,.3);max-width:320px';
      document.body.appendChild(el);
    }
    el.textContent = msg;
    clearTimeout(el.__t);
    if (ttl) el.__t = setTimeout(() => el.remove(), ttl);
  }

  /* ---------- scraping ---------- */
  const idOf = href => ((href || '').match(/\/internships\/(\d+)/) || [])[1];
  const LABELS = 'Internship Location:|Work mode:|Duration:|Stipend \\(Per Month\\):|Apply by';

  function grab(label, text) {
    const re = new RegExp(label + '\\s*(.*?)\\s*(?=' + LABELS + '|Under Scrutiny|$)', 'is');
    const m = text.match(re);
    return m ? m[1].replace(/\s+/g, ' ').trim() : '';
  }

  function collect() {
    const rows = new Map();
    const anchors = [...document.querySelectorAll('a[href*="/internships/"]')].filter(a => idOf(a.getAttribute('href')));
    for (const a of anchors) {
      const id = idOf(a.getAttribute('href'));
      if (rows.has(id)) continue;

      // climb to the largest ancestor that still contains only this one internship
      let card = a, el = a;
      while (el.parentElement && el.parentElement !== document.body) {
        el = el.parentElement;
        const ids = new Set([...el.querySelectorAll('a[href*="/internships/"]')].map(x => idOf(x.getAttribute('href'))).filter(Boolean));
        if (ids.size > 1) break;
        card = el;
      }

      const text = card.innerText || '';
      const own = [...card.querySelectorAll('a')].filter(x => idOf(x.getAttribute('href')) === id);
      const titleA = own.find(x => { const t = x.innerText.trim(); return t.length > 3 && !/:\s*$/.test(t) && !/^apply/i.test(t); });
      const compA = card.querySelector('a[href*="/companies/"]');
      const stipendRaw = grab('Stipend \\(Per Month\\):', text);
      const num = (stipendRaw.match(/[\d,]+/) || [''])[0].replace(/,/g, '');
      const applyBy = (text.match(/Apply by\s*(\d{4}-\d{2}-\d{2})/i) || [])[1] || '';

      rows.set(id, {
        'ID': id,
        'Title': titleA ? titleA.innerText.trim() : '',
        'Company': compA ? compA.innerText.replace(/^\s*at\s+/i, '').trim() : '',
        'Location': grab('Internship Location:', text),
        'Work Mode': grab('Work mode:', text),
        'Duration': grab('Duration:', text),
        'Stipend / Month': num && !/NaN/i.test(stipendRaw) ? Number(num) : stipendRaw,
        'Apply By': applyBy,
        'Status': /Under Scrutiny/i.test(text) ? 'Under Scrutiny' : '',
        'Internship Link': new URL(a.getAttribute('href'), location.origin).href,
        'Company Link': compA ? new URL(compA.getAttribute('href'), location.origin).href : ''
      });
    }
    return rows;
  }

  function scrollEverything() {
    window.scrollTo(0, document.documentElement.scrollHeight);
    document.querySelectorAll('*').forEach(el => {
      const cs = getComputedStyle(el);
      if ((cs.overflowY === 'auto' || cs.overflowY === 'scroll') && el.scrollHeight > el.clientHeight + 50) {
        el.scrollTop = el.scrollHeight;
      }
    });
  }

  function findMoreButton() {
    const re = /^(load more|show more|view more|see more|more|next|next page|›|»|>)$/i;
    return [...document.querySelectorAll('button,a,[role=button]')].find(b => {
      const t = (b.innerText || b.getAttribute('aria-label') || '').trim();
      return re.test(t) && !b.disabled && b.getAttribute('aria-disabled') !== 'true' && !/disabled/i.test(b.className || '');
    });
  }

  async function waitForCards(ms) {
    const end = Date.now() + ms;
    while (Date.now() < end) {
      if (collect().size > 0) return true;
      await sleep(500);
    }
    return false;
  }

  async function runExport() {
    if (running) return;
    running = true;
    try {
      toast('Waiting for internships to load...');
      if (!(await waitForCards(25000))) { toast('No internships found on this page. Are you signed in?', 6000); return; }

      const all = new Map();
      let stable = 0;
      while (stable < 4) {
        scrollEverything();
        const btn = findMoreButton();
        if (btn) btn.click();
        await sleep(1600);
        const before = all.size;
        collect().forEach((v, k) => all.set(k, v));
        stable = all.size === before ? stable + 1 : 0;
        toast('Collecting... ' + all.size + ' internships found');
      }

      const data = [...all.values()];
      const ws = XLSX.utils.json_to_sheet(data);
      ws['!cols'] = [8, 60, 32, 20, 14, 12, 14, 12, 16, 60, 45].map(w => ({ wch: w }));
      const wb = XLSX.utils.book_new();
      XLSX.utils.book_append_sheet(wb, ws, 'Internships');
      const d = new Date().toISOString().slice(0, 10);
      let prefix = 'VTU_Internships';
      try { const st = await chrome.storage.local.get(['exportPrefix']); if (st.exportPrefix) prefix = String(st.exportPrefix); } catch (e) {}
      XLSX.writeFile(wb, prefix + '_' + d + '.xlsx');
      toast('Done! ' + data.length + ' internships saved to Excel.', 8000);
    } catch (e) {
      console.error(e);
      toast('Export failed: ' + e.message, 8000);
    } finally {
      running = false;
    }
  }

  /* ---------- automatic sign-in ---------- */
  function setVal(input, value) {
    const setter = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set;
    setter.call(input, value);
    input.dispatchEvent(new Event('input', { bubbles: true }));
    input.dispatchEvent(new Event('change', { bubbles: true }));
  }

  const rnd = (a, b) => a + Math.random() * (b - a);

  // type text into a field one character at a time, like a person would
  async function typeInto(input, text) {
    input.focus();
    input.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }));
    input.dispatchEvent(new MouseEvent('mouseup', { bubbles: true }));
    input.dispatchEvent(new MouseEvent('click', { bubbles: true }));
    setVal(input, '');
    let cur = '';
    for (const ch of text) {
      cur += ch;
      input.dispatchEvent(new KeyboardEvent('keydown', { key: ch, bubbles: true }));
      setVal(input, cur);
      input.dispatchEvent(new KeyboardEvent('keyup', { key: ch, bubbles: true }));
      await sleep(rnd(35, 95));
    }
    input.dispatchEvent(new Event('blur', { bubbles: true }));
  }

  // the Sign In button that belongs to the password field's own form (not one in the page header)
  function findSignInButton(pass) {
    const textRe = /^\s*(sign|log)\s*in\s*$/i;
    let el = pass;
    while (el && el !== document.body) {
      el = el.parentElement;
      if (!el) break;
      const btn = [...el.querySelectorAll('button,input[type=submit]')]
        .find(b => b.type === 'submit' || textRe.test(b.innerText || b.value || ''));
      if (btn) return btn;
    }
    return null;
  }

  /* ---------- full-screen sign-in overlay ---------- */
  const JOKES = [
    'Convincing VTU that you are not a robot... (we are totally not) \u{1F916}',
    'Bribing the login page with good vibes \u2728',
    'Asking the server nicely. Please and thank you \u{1F64F}',
    'Your future stipend is loading... \u{1F4B8}',
    'Pretending to be human. Blink. Blink. \u{1F440}',
    'Warming up your placement magic \u{1F525}',
    'Tip: coffee first, internships next \u2615',
    'Polishing your CGPA, just in case \u{1F4DA}',
    'No bugs were harmed in this login \u{1F41B}',
    'Manifesting a 100% PPO \u{1F680}'
  ];

  function createOverlay() {
    const host = document.createElement('div');
    host.id = '__vtu_overlay_host';
    host.style.cssText = 'position:fixed;inset:0;z-index:2147483647;';
    const root = host.attachShadow({ mode: 'open' });
    let logo = ''; try { logo = chrome.runtime.getURL('icons/icon128.png'); } catch (e) {}
    root.innerHTML = `
<style>
  *{box-sizing:border-box}
  .wrap{position:fixed;inset:0;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:18px;
    background:radial-gradient(circle at 50% 35%,rgba(21,122,49,.96),rgba(12,84,36,.98) 55%,#06301a);
    backdrop-filter:blur(10px);color:#fff;font-family:system-ui,-apple-system,"Segoe UI",sans-serif;cursor:wait;overflow:hidden;text-align:center;padding:24px}
  .tri{position:absolute;top:0;left:0;right:0;height:8px;background:linear-gradient(90deg,#e46c24 0 33.3%,#fff 33.3% 66.6%,#249c3c 66.6% 100%)}
  .logo{width:92px;height:92px;border-radius:50%;background:#fff;border:3px solid #fff;animation:glow 1.6s ease-in-out infinite}
  h1{margin:0;font-size:22px;letter-spacing:.3px}
  .ring{position:relative;width:132px;height:132px}
  .ring svg{width:132px;height:132px;transform:rotate(-90deg)}
  .ring circle{fill:none;stroke-width:9}
  .ring .bg{stroke:rgba(255,255,255,.18)}
  .ring .fg{stroke:#fc843c;stroke-linecap:round;stroke-dasharray:339.3;stroke-dashoffset:0;transition:stroke-dashoffset 1s linear}
  .num{position:absolute;inset:0;display:flex;align-items:center;justify-content:center;font-size:50px;font-weight:800;font-variant-numeric:tabular-nums}
  .msg{min-height:48px;max-width:420px;font-size:16px;line-height:1.4;animation:pop .45s ease}
  .sub{font-size:12px;opacity:.7}
  .cancel{margin-top:6px;background:none;border:0;color:#ffd9c2;font-size:12px;text-decoration:underline;cursor:pointer}
  .foot{position:absolute;bottom:14px;font-size:12px;opacity:.75}
  .heart{color:#ff4d79;display:inline-block;animation:beat 1.2s infinite}
  .float{position:absolute;bottom:-40px;font-size:26px;opacity:.0;animation:rise 7s linear infinite}
  @keyframes glow{0%,100%{box-shadow:0 0 0 4px rgba(252,132,60,.8),0 0 20px rgba(252,132,60,.4)}50%{box-shadow:0 0 0 10px rgba(252,132,60,.35),0 0 44px rgba(252,132,60,.7)}}
  @keyframes pop{from{opacity:0;transform:translateY(8px) scale(.97)}to{opacity:1;transform:none}}
  @keyframes beat{0%,100%{transform:scale(1)}50%{transform:scale(1.3)}}
  @keyframes rise{0%{transform:translateY(0) rotate(0);opacity:0}10%{opacity:.8}100%{transform:translateY(-110vh) rotate(40deg);opacity:0}}
</style>
<div class="wrap">
  <div class="tri"></div>
  <span class="float" style="left:8%;animation-delay:0s">\u{1F393}</span>
  <span class="float" style="left:24%;animation-delay:2s">\u{1F4B8}</span>
  <span class="float" style="left:42%;animation-delay:4s">\u{1F680}</span>
  <span class="float" style="left:61%;animation-delay:1s">\u{1F4BB}</span>
  <span class="float" style="left:78%;animation-delay:3s">\u2B50</span>
  <span class="float" style="left:91%;animation-delay:5s">\u{1F4DA}</span>
  <img class="logo" src="${logo}" alt="">
  <h1>Signing you in to VTU Internyet</h1>
  <div class="ring">
    <svg viewBox="0 0 120 120"><circle class="bg" cx="60" cy="60" r="54"/><circle class="fg" cx="60" cy="60" r="54"/></svg>
    <div class="num">\u2328\uFE0F</div>
  </div>
  <div class="msg">Typing your details like a human... \u{1F9D1}\u200D\u{1F4BB}</div>
  <div class="sub">Hands off the keyboard, we've got this</div>
  <button class="cancel">Cancel (Esc)</button>
  <div class="foot">Made with <span class="heart">\u2764</span> by Bhuvan A R</div>
</div>`;
    document.documentElement.appendChild(host);

    const $q = s => root.querySelector(s);
    const num = $q('.num'), msg = $q('.msg'), ring = $q('.fg'), sub = $q('.sub');
    const C = 339.3;
    let cancelled = false, onCancel = null;

    const prevOverflow = document.documentElement.style.overflow;
    document.documentElement.style.overflow = 'hidden';

    // swallow real (trusted) keyboard input, except Escape
    const block = e => {
      if (!e.isTrusted) return;
      if (e.key === 'Escape' && e.type === 'keydown') { cancel(); return; }
      e.preventDefault(); e.stopPropagation();
    };
    const evs = ['keydown', 'keypress', 'keyup'];
    evs.forEach(t => window.addEventListener(t, block, true));

    function cancel() { cancelled = true; if (onCancel) onCancel(); }
    $q('.cancel').onclick = cancel;

    function setMsg(t) {
      msg.textContent = t;
      msg.style.animation = 'none'; void msg.offsetWidth; msg.style.animation = '';
    }

    function remove() {
      evs.forEach(t => window.removeEventListener(t, block, true));
      document.documentElement.style.overflow = prevOverflow;
      host.remove();
    }

    function countdown(sec) {
      return new Promise(resolve => {
        const jokes = [...JOKES].sort(() => Math.random() - 0.5);
        let left = sec, j = 0;
        const show = () => {
          num.textContent = String(left);
          ring.style.strokeDashoffset = String(C * (sec - left + 1) / sec);
          setMsg(jokes[j++ % jokes.length]);
          sub.textContent = 'Signing in automatically in ' + left + 's';
        };
        show();
        const t = setInterval(() => {
          left--;
          if (left <= 0) { clearInterval(t); resolve(!cancelled); }
          else show();
        }, 1000);
        onCancel = () => { clearInterval(t); resolve(false); };
      });
    }

    return {
      setMsg, countdown, remove,
      go() { num.textContent = '\u{1F680}'; setMsg("Let's go! Knocking on VTU's door... \u{1F6AA}"); sub.textContent = 'Almost there'; },
      get cancelled() { return cancelled; }
    };
  }

  let loginBusy = false;
  async function fillLogin(manual) {
    if (loginBusy || !alive()) return;
    let s;
    try { s = await chrome.storage.local.get(['email', 'password', 'autoSignIn', 'signInDelay']); } catch (e) { return; }
    if (!s.email || !s.password) return;
    if (!manual && s.autoSignIn === false) return;
    loginBusy = true;
    let ov = null;
    try {
      let email, pass;
      for (let i = 0; i < 60 && !(email && pass); i++) {
        pass = document.querySelector('input[type=password]');
        email = document.querySelector('input[type=email]') ||
                document.querySelector('input[name*=email i], input[id*=email i], input[placeholder*=email i]') ||
                (pass && [...document.querySelectorAll('input[type=text]')][0]);
        if (!(email && pass)) await sleep(250);
      }
      if (!email || !pass) return;

      ov = createOverlay();
      await sleep(rnd(600, 1200));
      await typeInto(email, s.email);
      await sleep(rnd(300, 700));
      await typeInto(pass, s.password);

      const delay = Math.min(15, Math.max(3, Number(s.signInDelay) || 5));
      if (!(await ov.countdown(delay))) return;

      // loop guard: never auto-click more than once per 10 seconds
      const last = Number(sessionStorage.getItem('__vtu_login_try') || 0);
      if (Date.now() - last < 10000) return;
      sessionStorage.setItem('__vtu_login_try', String(Date.now()));

      const btn = findSignInButton(pass);
      ov.go();
      await sleep(500);
      if (btn) btn.click();
      else { ov.remove(); ov = null; toast('Could not find the Sign In button. Please click it.', 6000); return; }

      // keep the screen locked until the site leaves /sign-in (max 8s)
      for (let i = 0; i < 16 && location.pathname.startsWith('/sign-in'); i++) await sleep(500);
    } catch (e) {
      if (!/context invalidated/i.test(String(e && e.message))) console.error(e);
    } finally {
      if (ov) ov.remove();
      loginBusy = false;
    }
  }

  /* ---------- wiring ---------- */
  chrome.runtime.onMessage.addListener(msg => {
    if (msg.type === 'EXPORT') runExport();
    if (msg.type === 'FILL_LOGIN') fillLogin(true);
  });

  // runs on every page change (the site is a single-page app), so redirects to sign-in are caught too
  let lastPath = '';
  const watcher = setInterval(() => {
    if (!alive()) { clearInterval(watcher); return; }
    if (location.pathname === lastPath) return;
    lastPath = location.pathname;
    if (lastPath.startsWith('/sign-in')) fillLogin();
  }, 700);

  (async () => {
    if (!alive()) return;
    let s;
    try { s = await chrome.storage.local.get(['pendingExport']); } catch (e) { return; }
    if (location.pathname.startsWith('/internships') && s.pendingExport) {
      await chrome.storage.local.set({ pendingExport: false });
      runExport();
    }
  })();
})();
