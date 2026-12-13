# Solstice

Solstice is an offline-first personal productivity Android app (with full browser support) combining a Focus Pomodoro timer, a 41-layer isolated acoustic soundscape studio, a Stockfish 19 chess analysis board, habit tracking, multi-currency budgeting with savings goals, and a tasks & Markdown notes vault.

## Features

- **Focus Timer & Soundscape Studio**: Customizable Pomodoro timer that automatically stops playing audio when a session finishes, paired with 30 isolated solo acoustic instruments, 8 real field-recorded nature sounds, 3 focus noise generators, 23 built-in mixes, and offline custom track uploads with category tagging and editing.
- **Chess Studio (Stockfish 19 WASM)**: Offline single-threaded Stockfish 19 engine with live depth analysis, evaluation bar, hints, skill levels 1–20, move review navigation, opening win-rate tracking, and PGN/FEN import and export.
- **Habits & Consistency**: Custom daily habits with Today/Yesterday logging, streaks, archiving, and a 16-week consistency heatmap.
- **Money & Savings Goals**: Multi-currency wallet (`$`, `₹`, `€`, `£`, `¥`), transaction editing, search, CSV export, category breakdown, and automated daily savings-pace planning.
- **Tasks & Notes Vault**: 3-column Kanban board and offline Markdown notes with live preview.
- **Screen Time Monitor**: Real-time Android `UsageStatsManager` app tracking when installed as an APK, with manual logging fallback in browsers.
- **100% Offline Backup**: Export and restore all app data as a single JSON file.

## Build the Android APK

Push this repository to GitHub and open the **Actions** tab. The included workflow (`Build Android APK`) automatically downloads Stockfish 19 WASM and the Creative Commons / Public Domain `.ogg` audio assets into `app/src/main/assets/` and compiles a ready-to-install debug APK artifact (`Solstice-Debug-APK`).

## Run Locally in a Browser

```bash
cd app/src/main/assets
python3 -m http.server 8080 --bind 127.0.0.1
```

Then open `http://127.0.0.1:8080` in Chrome or Brave.

## Audio & Engine Credits

- Chess engine: [stockfish.js](https://github.com/nmrugg/stockfish.js) (Stockfish 19 Lite Single-Threaded WASM, GPLv3)
- Acoustic instrument and nature recordings: Public Domain, CC0, and CC-BY audio files sourced from [Wikimedia Commons](https://commons.wikimedia.org/).

## License

MIT
