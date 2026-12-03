const LIST_URL = 'https://vtu.internyet.in/internships?internshipType=Stipend';
const SITE = 'https://vtu.internyet.in/';
const $ = id => document.getElementById(id);
const say = t => { $('msg').textContent = t; setTimeout(() => { if ($('msg').textContent === t) $('msg').textContent = ''; }, 4000); };

$('ver').textContent = 'v' + chrome.runtime.getManifest().version;

async function activeTab() {
  const [tab] = await chrome.tabs.query({ active: true, currentWindow: true });
  return tab;
}

// Send a message to the page. If the page was opened before the extension was
// installed/reloaded, the content script is missing, so inject it and retry.
async function send(tab, msg) {
  try {
    await chrome.tabs.sendMessage(tab.id, msg);
    return true;
  } catch (e) {
    try {
      await chrome.scripting.executeScript({
        target: { tabId: tab.id },
        files: ['lib/xlsx.full.min.js', 'content.js']
      });
      await new Promise(r => setTimeout(r, 300));
      await chrome.tabs.sendMessage(tab.id, msg);
      return true;
    } catch (e2) {
      return false;
    }
  }
}

function setChip(on) {
  $('chip').textContent = on ? 'AUTO SIGN-IN ON' : 'NOT SAVED';
  $('chip').className = 'chip' + (on ? ' on' : '');
}

chrome.storage.local.get(['email', 'password'], s => {
  $('email').value = s.email || '';
  $('password').value = s.password || '';
  setChip(!!(s.email && s.password));
});

// live clock in Indian Standard Time
function tickClock() {
  const now = new Date();
  $('time').textContent = new Intl.DateTimeFormat('en-IN', {
    timeZone: 'Asia/Kolkata', hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: true
  }).format(now).toUpperCase();
  $('day').textContent = new Intl.DateTimeFormat('en-IN', { timeZone: 'Asia/Kolkata', weekday: 'long' }).format(now);
  $('date').textContent = new Intl.DateTimeFormat('en-IN', { timeZone: 'Asia/Kolkata', day: '2-digit', month: 'short', year: 'numeric' }).format(now);
}
tickClock();
setInterval(tickClock, 1000);

$('eye').onclick = () => {
  const p = $('password');
  p.type = p.type === 'password' ? 'text' : 'password';
};

$('save').onclick = async () => {
  const email = $('email').value.trim();
  const password = $('password').value;
  if (!email || !password) { say('Enter email and password.'); return; }
  await chrome.storage.local.set({ email, password });
  setChip(true);
  const tab = await activeTab();
  if (tab && tab.url && tab.url.startsWith(SITE + 'sign-in')) {
    const ok = await send(tab, { type: 'FILL_LOGIN' });
    say(ok ? 'Saved. Signing in...' : 'Saved. Refresh the sign-in page.');
  } else {
    say('Saved. Auto sign-in (5s countdown) is on.');
  }
};

$('export').onclick = async () => {
  const tab = await activeTab();
  await chrome.storage.local.set({ pendingExport: true });
  await chrome.tabs.update(tab.id, { url: LIST_URL });
  say('Exporting... watch the box on the page.');
};

$('exportHere').onclick = async () => {
  const tab = await activeTab();
  if (!tab || !tab.url || !tab.url.startsWith(SITE + 'internships')) {
    say('Open the internships page first.');
    return;
  }
  const ok = await send(tab, { type: 'EXPORT' });
  say(ok ? 'Exporting... watch the box on the page.' : 'Refresh the page and try again.');
};

// dropdown sections: remember which one was open last
chrome.storage.local.get(['openSection'], s => {
  const id = s.openSection;
  if (id === 'none') document.querySelectorAll('details.sec').forEach(d => d.open = false);
  else if (id && $(id)) $(id).open = true;
});
document.querySelectorAll('details.sec').forEach(d => {
  d.addEventListener('toggle', () => {
    if (d.open) chrome.storage.local.set({ openSection: d.id });
    else if (![...document.querySelectorAll('details.sec')].some(x => x.open)) chrome.storage.local.set({ openSection: 'none' });
  });
});
