const $ = id => document.getElementById(id);
const B = window.AndroidPopup;
const KEYS = ['email', 'password', 'autoSignIn', 'signInDelay', 'startPage', 'exportPrefix'];
const say = t => { $('msg').textContent = t; setTimeout(() => { if ($('msg').textContent === t) $('msg').textContent = ''; }, 3500); };

function setChip(on) {
  $('chip').textContent = on ? 'SAVED' : 'NOT SAVED';
  $('chip').className = 'chip' + (on ? ' on' : '');
}
function refreshPage() { chrome.tabs.sendMessage(1, { type: 'REFRESH' }); }

function load() {
  chrome.storage.local.get(KEYS, s => {
    $('email').value = s.email || '';
    $('password').value = s.password || '';
    $('autoSignIn').checked = s.autoSignIn !== false;
    $('signInDelay').value = String(s.signInDelay || 5);
    $('startPage').value = s.startPage || 'home';
    $('exportPrefix').value = s.exportPrefix || '';
    setChip(!!(s.email && s.password));
  });
}
load();

$('eye').onclick = () => { const p = $('password'); p.type = p.type === 'password' ? 'text' : 'password'; };

$('save').onclick = () => {
  const email = $('email').value.trim();
  const password = $('password').value;
  const prefix = $('exportPrefix').value.trim().replace(/[^A-Za-z0-9_-]/g, '_');
  chrome.storage.local.set({
    email, password,
    autoSignIn: $('autoSignIn').checked,
    signInDelay: Number($('signInDelay').value),
    startPage: $('startPage').value,
    exportPrefix: prefix
  });
  $('exportPrefix').value = prefix;
  setChip(!!(email && password));
  refreshPage();
  say('Settings saved \u2713');
};

$('clearLogin').onclick = () => {
  B.removeKeys(JSON.stringify(['email', 'password']));
  refreshPage();
  load();
  say('Saved login cleared.');
};

$('clearSite').onclick = () => B.clearSiteData(); // the app asks for confirmation

$('back').onclick = () => B.closeSettings();

const appV = B.appVersion();
$('ver').textContent = appV;
$('fver').textContent = appV;
$('checkUpdate').onclick = () => B.checkUpdate();
