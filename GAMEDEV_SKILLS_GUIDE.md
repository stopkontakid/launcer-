# Panduan Lokal: `awesome-gamedev-agent-skills` via `npx skills`

Panduan ini berisi perintah siap pakai untuk memasang dan mengelola koleksi skill pengembangan game **`gamedev-skills/awesome-gamedev-agent-skills`** di **terminal lokal** atau **GitHub Codespaces**.

> **Catatan Penting**
> - Perintah `npx skills` hanya memasang instruksi **AI coding agent** (`SKILL.md`) di komputer lokal/Codespaces Anda (seperti Gemini CLI, Claude Code, Cursor, atau Codex).
> - Perintah ini **tidak** mengubah aplikasi **Downhill Native Android**, **tidak** memengaruhi build Gradle/NDK/GitHub Actions, dan **bukan** library runtime untuk emulator **Play!**.

---

## 1. Prasyarat

Pastikan **Node.js** dan **npx** sudah terpasang di terminal lokal atau GitHub Codespaces Anda:

```bash
node -v
npx -v
```

Jika belum ada di mesin lokal, instal Node.js LTS terlebih dahulu dari `https://nodejs.org`. Di **GitHub Codespaces**, `node` dan `npx` biasanya sudah tersedia (atau dapat dipasang lewat Dev Containers / `nvm`).

---

## 2. Perintah Instalasi

### Pasang seluruh koleksi skill

```bash
npx skills add gamedev-skills/awesome-gamedev-agent-skills
```

Perintah ini akan menarik koleksi skill game development (lintas engine seperti Godot, Unity, Unreal, Bevy, Phaser, Three.js, Roblox, ditambah skill *game feel*, matematika/fisika game, dan pipeline aset) beserta *router* bawaannya ke folder skill agen AI di workspace atau lingkungan global Anda.

### Pasang satu skill tertentu saja (direkomendasikan agar konteks ringan)

```bash
npx skills add gamedev-skills/awesome-gamedev-agent-skills --skill <nama-skill>
```

Ganti `<nama-skill>` dengan nama skill yang Anda butuhkan dari hasil pencarian.

---

## 3. Mengelola Skill

| Tujuan | Perintah |
| --- | --- |
| Melihat semua skill yang terpasang | `npx skills list` |
| Mencari skill di indeks publik | `npx skills find [kata-kunci]` |
| Memasang satu skill spesifik | `npx skills add <owner/repo> --skill <nama-skill>` |

Contoh mencari skill terkait fisika atau shader:

```bash
npx skills find gamedev
npx skills find godot
```

---

## 4. Tips Penggunaan & Keamanan

1. **Manfaatkan *router* skill bawaan** — repositori ini memuat 80+ skill. Biarkan *router* memuat **2–3 skill paling relevan** sesuai engine dan tugas yang sedang Anda kerjakan agar respons agen AI tetap fokus dan tidak membengkak.
2. **Jangan campur dengan build Android** — jalankan perintah ini di terminal lokal/Codespaces hanya untuk kebutuhan asisten coding AI. Anda tidak perlu menambahkan `package.json` ke repositori **Downhill Native Android** bila tidak membutuhkannya.
3. **Tinjau sebelum commit** — jika `npx skills add` membuat folder skill baru di root proyek (misalnya `.agents/`, `.claude/`, `.cursor/`, dll.), periksa dengan `git status` sebelum melakukan `git push` agar repositori tetap rapi.
4. **Cek dokumentasi resmi sebelum pakai flag baru** — untuk opsi CLI terbaru (seperti cakupan global vs lokal atau pembaruan), jalankan `npx skills --help` di terminal Anda.

---

## 5. Troubleshooting Singkat

- **`npx: command not found`**: Instal Node.js LTS lalu buka ulang terminal.
- **Koneksi gagal / timeout**: Pastikan terminal atau Codespaces memiliki akses internet ke npm registry dan GitHub, lalu jalankan ulang perintah.
- **Skill tidak terbaca oleh agen AI**: Pastikan Anda menjalankan `npx skills list` di direktori proyek yang sama, lalu mulai ulang sesi asisten coding AI Anda agar daftar skill dimuat ulang.
