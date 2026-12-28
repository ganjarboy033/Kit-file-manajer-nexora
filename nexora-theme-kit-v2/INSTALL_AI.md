# Memasang Nexora ke AI lain (dengan perintah slash)

Inti pemasangannya sama: **taruh folder kit di proyek** (disarankan `.nexora/`), lalu **taruh satu berkas instruksi** sesuai AI-nya.
Setelah itu AI paham perintah `/nexora ...` dan tahu cara memasang + memvalidasi lewat `scripts/nx.js`.

```
proyek-anda/
  .nexora/              <- seluruh isi nexora-theme-kit-v2 (zip diekstrak ke sini)
  <berkas instruksi>    <- salin dari .nexora/ai-adapters/ sesuai tabel
```

| AI / tool | Salin dari `ai-adapters/` ke | Cara memanggil |
|---|---|---|
| **Claude Code** (skill) | seluruh folder kit → `.claude/skills/nexora-theme-kit/` (atau `~/.claude/skills/` untuk semua proyek) | otomatis dipakai saat relevan, atau `/nexora-theme-kit ...` |
| **Claude Code** (slash command) | `.claude/commands/nexora.md` → `.claude/commands/` | `/nexora tab material you` |
| **Claude.ai / Claude Desktop** (Skills) | zip folder kit (SKILL.md harus di akar folder) → Settings > Capabilities > Skills > Upload | sebut tugasnya atau `/nexora ...` di chat |
| **Gemini CLI** | `GEMINI.md` → akar proyek; `.gemini/commands/nexora.toml` → `.gemini/commands/` | `/nexora tab material you` |
| **Cursor** | `.cursor/rules/nexora.mdc` → `.cursor/rules/` | tulis `/nexora ...` di chat agen |
| **GitHub Copilot** | `.github/copilot-instructions.md` → `.github/` | tulis `/nexora ...` di chat |
| **Codex / Jules / agen lain pembaca AGENTS.md** | `AGENTS.md` → akar proyek | tulis `/nexora ...` |
| **Replit Agent** | `replit.md` → akar proyek | tulis `/nexora ...` di prompt agen |
| **Google AI Studio / chat tanpa akses berkas** | tempel isi `AI_STUDIO_PROMPT_ID.txt` + lampirkan zip | tulis perintah slash setelah prompt |

Catatan jujur: nama berkas/folder di atas adalah konvensi yang saya ketahui per tool dan bisa berubah antarversi.
Bila tool Anda memakai lokasi lain, isi berkas tetap sama; cukup letakkan sesuai dokumentasi tool tersebut.
Di tool yang tidak mendukung slash command sungguhan, `/nexora ...` hanyalah teks di chat; instruksi di berkas tetap membuat AI memperlakukannya sebagai perintah.

## Mencoba tanpa AI

```
node .nexora/scripts/nx.js "/material tab you"      # validasi + atribut CSS + ekspor native
node .nexora/scripts/nx.js --list loader            # daftar pilihan
node .nexora/scripts/nx.js --json "/mori"           # keluaran mesin
```
Butuh Node 16+. State tersimpan di `.nexora-state.json` (hapus dengan `--reset`).

## Perintah yang dipahami

Lihat `docs/SLASH_COMMANDS.md`. Ringkasnya: `/theme`, `/surface`, `/tab`, `/corner`, `/bg`, `/loader`, `/lottie`, `/glass`, `/font`, `/accent`, `/alpha`,
`/pack`, `/install native|css|css-first|semi`, `/export`, `/list`, `/random`, `/reset`, dan bentuk bebas seperti `/material tab you`, `/3d tab`, `/kosmik`, `/mori`.
