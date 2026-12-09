# SimpleVolleyballStats (SVS) 🏐

> **Fast, Offline-First Volleyball Match Tracking, Scouting & Analytics Application (v1.10.0)**

**SimpleVolleyballStats (SVS)** is a landscape-optimized Android/KMP application built for coaches, analysts, and tournament statisticians to record live volleyball matches using a zero-friction, button-only **DataVolley-inspired** workflow — completely offline with local persistence, instant match/cumulative reports, and native PDF export.

---

## ✨ Features

### 📊 Live Match Tracking
- **Single Team Mode:** Full-height court view on the left with a compact ScoreBoard stacked above a standardized **3×2 Action Panel** on the right.
- **Dual Team Mode:** Scout both teams simultaneously on a single landscape screen using a **Master/Slave ViewModel** synchronization architecture.
- **Unrestricted 6-Action Entry + DataVolley Quality Codes:** Record **Serve, Receive, Set, Spike, Block, Dig** at any moment without ball-state locks, with instant outcome selection (`#` Perfect, `+` Positive, `!` Neutral, `-` Negative, `/` Overpass/Blocked, `=` Error).
- **Complementary Opponent Actions (Dual Team):** After recording an **Ace (`#`)**, **Blocked Spike (`/`)**, or **Stuff Block (`#`)**, a position-colored (`4-3-2` / `5-6-1`) 1-tap prompt lets you credit the opposing player's missed reception (`=`), block (`#`), or blocked attack (`/`) without double-counting points.
- **Quick Point, Rule Faults, Cards (`±`) & Serve Controls:** Tap scoreboard `+1` / `−1` controls to adjust scores directly, use `🏐↔` to flip serving possession, or open the 3-tab `±` dialog for **Opponent Errors (+1)** (with automatic side-out rotation & Pos 1 server selection), **Team / Individual Rule Faults (-1)** (supporting optional player attribution for Net Touch, Foot Fault, and Double Touch while keeping Rotation Faults team-level), and **FIVB Cards** (**Yellow**, **Red**, **Yellow+Red Together / Expulsion**, **Yellow+Red Separate / Disqualification**, and **Green / Fair Play**) for both teams/players.
- **Smart Auto-Selection:** Automatically switches active team after serve, selects the on-court **Setter (`P`)** after receive/dig, selects the front-row **Outside Hitter (`KS`)** after a non-error set, and selects the **Position 1** server after side-out rotations (including `±` points; toggleable in Settings).
- **Configurable Match Rules:** Supports **Best of 5** (3 sets to win) or **Best of 3** (2 sets to win), with selectable regular-set target scores (**25, 21, or 15 points**) and automatic **15-point tie-break** decider sets.
- **Pause, Resume & Safe Exit:** Save unfinished matches and resume from the Home screen's **"Devam Et"** card & scrollable modal dialog, finish and generate reports, or discard without saving — with inline team name editing before saving.

### 👥 Team, Roster & In-Match Court Management
- **Number-Only Quick Setup:** Create teams and add rosters rapidly by entering jersey numbers (`"1 4 7 12"` or `"1-12"`); player names are optional. Teams with fewer than 6 players prompt to add missing numbers before starting a match.
- **Roles & Scouting Notes:** Assign positions (`P`, `PÇ`, `KS`, `OO`, `L`) and custom player notes both before and during live matches.
- **Live Court Controls:**
  - **Pastel Position-Coded Court Tiles:** On-court player cards (as well as substitution and complementary action grids) use soft, low-saturation position colors (`P` blue, `PÇ` rose, `KS` sage green, `OO` lavender, `L` warm gold) for instant visual recognition.
  - **Start-Empty & Tap-to-Assign:** Skip pre-match lineup setup with **"⚡ Boş Başla (Sahada Diz)"** (or start with partial slots) and tap any empty `+` slot during the match to assign a bench player or add a jersey number on the spot.
  - **Court-Mirrored Substitutions (`4-3-2` / `5-6-1`):** On-court players mirror their exact court positions; Liberos are locked from regular subs; cross-position substitutions let you either **update** the incoming player's position or **keep** their existing role (e.g. `P ↔ PÇ` double-subs).
  - **Rotation-Safe Multi-Libero Support (`L`):** Single-tap toggle for 1 libero or selector menu for multiple liberos. Tracks the Libero's active rotated court slot so rotations never misplace the Middle Blocker (`OO`), automatically exits when rotating to the front row, and works consistently across both Single and Dual Team modes.
  - **Rotation & Position Swap:** One-tap rotation and 2-tap **in-match court position swapping**.
- **Safe Deletion:** Confirmation dialogs protect against accidentally deleting teams, players, or unfinished/finished matches.

### 📈 Scouting Reports & Customizable Native PDF Export
- **Match Reports:** Set-by-set scores, team totals, DataVolley efficiency/positivity metrics (`Pos %`, `Eff %`), **role-aware player summary badges** (Libero `Manşet/Sav.` + `Pozitif %`, Setter `Pas %` + `Pozitif %`, attackers `Sayı / Hata / Net / Poz %`), per-player & team-level **Rule Faults & Card badges**, jersey-number/points/errors/activity sorting, concise **Tehdit** / **Hedef** highlights, vertically stacked action-ordered scouting notes (`Smaç → Karşılama → Servis → Blok → Savunma → Pas`) with role-aware fallbacks, an embedded **DataVolley 6×6 Symbol Guide**, and bottom-right **`SVS-AYO月 v1.10.0`** signature.
- **Per-Player Pie Charts:** Fixed 3×2 action breakdown charts (`Serve`, `Receive`, `Spike`, `Block`, `Dig`, `Set`) for every player, plus custom scouting notes.
- **Cumulative Multi-Match Team Reports:** Aggregates stats across all saved matches (finished and unfinished) on the Team Detail screen, with total sets won/lost, a full match results popup, and live **"Anlık Rapor"** access for in-progress matches.
- **Customizable Native PDF Export:** Opens an export options dialog before generating multi-page PDFs (Android `PdfDocument` + `FileProvider`) — choose **Page Layout** (**Yatay Geniş 842×520** 6-column single-row player cards by default, or **Dikey A4 595×842**), pick **Player Summary Metric Mode** (`Mevkiye Göre`, `Genel Pozitif %`, `Klasik (Sayı/Net)`), include team & player **Rule Faults / Cards**, toggle **Tehdit/Hedef**, **Player Notes**, **Individual Player Cards**, **Hide 0-Action Players**, and the **DataVolley Symbol Table**, pick **Sort Order** (`Forma No`, `En Çok Sayı`, `En Çok Aksiyon`), filter which matches (with **Select All**) or teams are included, and stamp the bottom-right raster **`[icon] SVS-AYO月 v1.10.0`** signature.

### ⚙️ Settings & DataVolley Reference
- **2-Column Landscape Settings:** Theme switcher (`Açık`, `Koyu`, `Saha Yeşili`, `Okyanus Mavisi`, and **`月 SVS İmza`** inspired by the app icon's navy/crimson/orange palette), Match Format & Rules, and Smart Auto-Selection toggle.
- **Interactive DataVolley 6×6 Matrix Guide:** Color-coded action & quality reference table with a **Full-Screen** viewer, Positivity/Efficiency formulas, and position legend.
- **Database Summary & Cleanup:** Live counts for Teams, Players, Finished Matches, and Unfinished Matches, with confirmation dialogs to clear unfinished matches or reset all data.

---

## 🏗️ Architecture

This project follows **Clean Architecture** with **MVI** (`MatchIntent` → `MatchViewModel` → `MatchState`).

```text
composeApp/src/commonMain/kotlin/.../
├── presentation/
│   ├── screens/
│   │   ├── home/          # Home hub, unfinished match banner, quick team creation
│   │   ├── match/         # Single & Dual team match screens, court & roster dialogs
│   │   ├── report/        # Match report screen & PieChart components
│   │   ├── team/          # Team detail, cumulative stats & player management
│   │   └── settings/      # Match rules, themes, DataVolley 6x6 matrix & DB management
│   ├── navigation/        # Compose Navigation graph
│   └── theme/             # Material 3 themes (Light, Dark, Court Green, Ocean Blue, 月 SVS İmza)
├── domain/
│   ├── model/             # Team, Player, Match, Action, ActionResult, AppSettings
│   ├── repository/        # Repository interfaces
│   ├── service/           # MatchReportGenerator, ReportFormatter, ShareManager (expect/actual)
│   └── usecase/           # JerseyNumberParser & domain use cases
└── data/
    ├── local/             # SQLDelight database & driver factory
    └── repository/        # SQLDelight & DataStore repository implementations
```

---

## 🛠️ Tech Stack

| Layer | Technology |
|---|---|
| Language | Kotlin Multiplatform (Android target active) |
| UI | Jetpack Compose / Compose Multiplatform (Material 3, landscape-optimized) |
| State Management | `StateFlow` + MVI (`MatchIntent`) |
| Dependency Injection | Koin |
| Local Database | SQLDelight (SQLite) |
| Preferences | Jetpack DataStore (`preferences-core`) |
| PDF Generation | Android `android.graphics.pdf.PdfDocument` + `FileProvider` |
| Navigation | Compose Navigation |

---

## 📁 Repository Structure

```text
SimpleVolleyballStats/
└── Simple_Volleyball_Stats/
    ├── composeApp/
    │   └── src/
    │       ├── commonMain/    # Shared UI, domain, SQLDelight schema & data layer
    │       ├── androidMain/   # Android entry point, adaptive 月 icon, SQLDelight driver, PDF ShareManager
    │       └── iosMain/       # iOS driver/share stubs
    ├── iosApp/                # Xcode wrapper project
    ├── build.gradle.kts
    └── README.md
```

---

## 🚀 Getting Started

### Prerequisites
- **Android Studio** (with KMP/Compose support)
- **JDK 17+**

### Build & Run (Android)
1. Open `Simple_Volleyball_Stats/` in Android Studio (or run via CLI).
2. Sync Gradle and run on an Android device or emulator (landscape orientation recommended):
   ```bash
   ./gradlew :composeApp:compileDebugKotlinAndroid
   ```

---

## 🤝 Dual Team Mode — How It Works

`DualTeamMatchScreen` runs two `MatchViewModel` instances simultaneously:

- **Home ViewModel (Master):** Single source of truth for score, serving team, set count, match rules, and DB match row.
- **Away ViewModel (Slave):** Records away-team actions and stats, syncing score/serve/set/ball-state from Master via `SyncPeerState`.

```text
[Away action recorded]
       ↓
awayState.lastAction updates
       ↓
LaunchedEffect in DualTeamMatchScreen
       ↓
homeViewModel.handleIntent(AddHomePoint / AddAwayPoint / UpdateBallState)
       ↓
homeState updates → LaunchedEffect → awayViewModel.SyncPeerState(...)
```

Complementary opponent stats (e.g., missed reception on Ace, block on Blocked Spike) are recorded via `RecordComplementaryAction` without mutating score or rotation.

---

## 📄 License

Developed by **Ahmet Yusuf Oğuz** — Gebze Technical University (CSE 496), 2025–2026. All rights reserved.
