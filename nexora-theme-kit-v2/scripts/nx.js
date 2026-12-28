#!/usr/bin/env node
/* Nexora CLI - dipakai AI agen untuk menjalankan/memeriksa perintah slash tanpa browser.
 *   node scripts/nx.js "/theme kosmik dark /tab material you"     -> terapkan ke state, tampilkan hasil + atribut CSS + ekspor Kotlin
 *   node scripts/nx.js --json "/mori"                              -> keluaran JSON (ok, errors, lines, state)
 *   node scripts/nx.js --list [domain]   |  --help  |  --reset     -> daftar / bantuan / hapus state
 * State disimpan di ./.nexora-state.json (ubah dengan --state <berkas>, matikan dengan --no-state).
 * Tidak mengubah berkas proyek lain; hanya membaca ../js/nexora*.js. */
'use strict';
const fs = require('fs');
const path = require('path');

const args = process.argv.slice(2);
function flag(name) { const i = args.indexOf(name); if (i < 0) return false; args.splice(i, 1); return true; }
function opt(name) { const i = args.indexOf(name); if (i < 0) return null; const v = args[i + 1]; args.splice(i, 2); return v; }

const asJson = flag('--json');
const noState = flag('--no-state');
const doReset = flag('--reset');
const listIdx = args.indexOf('--list');
const stateFile = path.resolve(opt('--state') || '.nexora-state.json');

global.window = global;
require(path.join(__dirname, '..', 'js', 'nexora.registry.js'));
const NX = require(path.join(__dirname, '..', 'js', 'nexora.js'));

if (flag('--help') || (!args.length && !doReset)) {
  console.log(NX.helpText());
  console.log('\nContoh: node scripts/nx.js "/material tab you" | --json "/mori" | --list tab | --reset');
  process.exit(0);
}
if (listIdx >= 0) { console.log(NX.run('/list ' + (args[listIdx + 1] || ''), { noSave: true, noUi: true }).lines.join('\n')); process.exit(0); }

if (!noState && fs.existsSync(stateFile)) {
  try { NX.set(JSON.parse(fs.readFileSync(stateFile, 'utf8'))); } catch (e) { console.error('Peringatan: state rusak, diabaikan (' + e.message + ')'); }
}
if (doReset) { NX.run('/reset', { noSave: true, noUi: true }); }
const cmd = args.join(' ').trim();
const res = cmd ? NX.run(cmd.charAt(0) === '/' ? cmd : '/' + cmd, { noSave: true, noUi: true }) : { ok: true, errors: [], lines: ['(state dikembalikan ke bawaan)'], effects: [], state: NX.state };

if (!noState && res.ok) fs.writeFileSync(stateFile, JSON.stringify(res.state, (k, v) => (k === 'photo' ? null : v), 2));

if (asJson) {
  console.log(JSON.stringify({ ok: res.ok, errors: res.errors, lines: res.lines, effects: res.effects, state: res.state }, null, 2));
} else {
  res.errors.forEach((e) => console.log('GAGAL: ' + e));
  res.lines.forEach((l) => console.log(l.indexOf('\n') >= 0 ? l : 'OK: ' + l));
  if (res.ok) {
    console.log('\n--- atribut CSS ---\n' + NX.exportState('css', res.state));
    console.log('\n--- native ---\n' + NX.exportState('kotlin', res.state));
  }
}
process.exit(res.ok ? 0 : 1);
