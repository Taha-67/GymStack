<h1>
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/brand/hero-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/brand/hero.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/brand/hero-mobile.svg">
  <img src="docs/readme/brand/hero.svg" width="100%" alt="GymStack. The gym, in view. Members, renewals and collections on your front-desk computer across Windows, macOS and Linux.">
</picture>
</h1>

<p align="center">
  <a href="https://taha-67.github.io/GymStack/#download"><img src="docs/readme/links/download.svg" width="146" alt="Download GymStack"></a>
  <a href="https://taha-67.github.io/GymStack/"><img src="docs/readme/links/website.svg" width="146" alt="Product website"></a>
  <a href="https://taha-67.github.io/GymStack/demo/"><img src="docs/readme/links/demo.svg" width="146" alt="Interactive browser demo"></a>
  <a href="https://github.com/Taha-67/GymStack/releases/latest"><img src="docs/readme/links/release.svg" width="146" alt="Latest release"></a>
  <a href="INSTALL.md"><img src="docs/readme/links/install.svg" width="146" alt="Installation guide"></a>
</p>

> GymStack **v2.0.0** is live on **[GitHub Releases](https://github.com/Taha-67/GymStack/releases/tag/v2.0.0)**. See the **[v2.0.0 release notes](docs/releases/v2.0.0.md)** and **[upgrade guide](INSTALL.md#upgrade-an-existing-workspace)** if upgrading from **[v1.7.0](https://github.com/Taha-67/GymStack/releases/tag/v1.7.0)**.

GymStack is an offline desktop application for single-branch gyms running natively on **Windows x64, macOS (Apple Silicon &amp; Intel) and Linux (x64 &amp; ARM64)**. The JavaFX application stores records locally on the front-desk computer. The **[browser Demo](https://taha-67.github.io/GymStack/demo/)** uses fictional, browser-local records. This checkout adds **Quick explore** and sample staff sign-in to the Demo source.

[Gym operations](#gym-operations) · [Native gallery](#native-gallery) · [System design](#system-design) · [Live access](#live-access-and-recovery) · [Install &amp; setup](#install-and-setup) · [Project documentation](#project-documentation)

<h2 id="gym-operations">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/chapters/chapter-01-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/chapters/chapter-01.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/chapters/chapter-01-mobile.svg">
  <img src="docs/readme/chapters/chapter-01.svg" width="100%" loading="lazy" alt="01 / Gym operations">
</picture>
</h2>

### Workflow coverage

Manage member and trainer records, resolve upcoming renewals, and record full or partial fees. Attendance, trainer schedules, business reports, and workspace tools are available to the appropriate staff roles.

<a href="docs/readme/system/capabilities.svg">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/system/capabilities-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/system/capabilities.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/system/capabilities-mobile.svg">
  <img src="docs/readme/system/capabilities.svg" width="100%" loading="lazy" alt="GymStack capabilities. Manage members, trainers, plans and subscriptions; review schedules, collections and renewals; record fees and keep Demo and Live data locally.">
</picture>
</a>

The diagrams illustrate application behavior with fictional examples. **[Browse the static artwork](docs/readme/still)** for still versions of the animated panels.

<a href="docs/readme/panels/overview.svg">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/panels/overview-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/panels/overview.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/panels/overview-mobile.svg">
  <img src="docs/readme/panels/overview.svg" width="100%" loading="lazy" alt="Overview. Membership status, collections and recent activity lead to the appropriate records. The queue highlights terms due for renewal.">
</picture>
</a>

### Collections and payment history

<a href="docs/readme/panels/revenue.svg">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/panels/revenue-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/panels/revenue.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/panels/revenue-mobile.svg">
  <img src="docs/readme/panels/revenue.svg" width="100%" loading="lazy" alt="Collections. The revenue chart draws monthly bars, then opens monthly collections with the exact total, payment count and a link to Payments.">
</picture>
</a>

- In **Dashboard**, choose three, six, or twelve months, or all history. Select a monthly bar for the total and payment count, then open the underlying records in **Payments**.
- Use **Recent activity** to reopen a recorded event. **[Monthly collections screenshot](site/assets/revenue-month.webp)**

### Members, plans and renewals

<a href="docs/readme/panels/people.svg">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/panels/people-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/panels/people.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/panels/people-mobile.svg">
  <img src="docs/readme/panels/people.svg" width="100%" loading="lazy" alt="Members and trainers. Select Allocate from a member record and check a trainer roster and remaining capacity before assigning the trainer.">
</picture>
</a>

<a href="docs/readme/panels/plans.svg">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/panels/plans-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/panels/plans.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/panels/plans-mobile.svg">
  <img src="docs/readme/panels/plans.svg" width="100%" loading="lazy" alt="Plans and subscriptions. Choose a plan with a fee and duration, select a member and set a subscription start date.">
</picture>
</a>

<a href="docs/readme/panels/renewals.svg">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/panels/renewals-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/panels/renewals.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/panels/renewals-mobile.svg">
  <img src="docs/readme/panels/renewals.svg" width="100%" loading="lazy" alt="Membership lifecycle. Upcoming and active terms progress toward expiration. The renewal queue brings expiring subscriptions into view and shows the outlook for later renewals.">
</picture>
</a>

### Fees, receipts and reports

<a href="docs/readme/panels/payments.svg">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/panels/payments-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/panels/payments.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/panels/payments-mobile.svg">
  <img src="docs/readme/panels/payments.svg" width="100%" loading="lazy" alt="Payments and receipts. An unpaid subscription offers Pay; recording a fee changes it to Paid. Open the stored payment to see the receipt details.">
</picture>
</a>

- Record cash, UPI, card, or bank-transfer fees against a subscription. A partial payment leaves a balance due. Each recorded payment retains its currency and a sequential receipt number.
- Open the payment to print or save a branded PDF receipt, or export a plain-text copy. **[Receipt screenshot](site/assets/receipt-details.webp)**

<a href="docs/readme/panels/reports.svg">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/panels/reports-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/panels/reports.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/panels/reports-mobile.svg">
  <img src="docs/readme/panels/reports.svg" width="100%" loading="lazy" alt="Business reporting. Review date-filtered revenue, plan performance, renewals and tax-ready payment ledgers with PDF, CSV and print exports.">
</picture>
</a>

### Schedule and workspace tools

<a href="docs/readme/panels/calendar.svg">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/panels/calendar-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/panels/calendar.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/panels/calendar-mobile.svg">
  <img src="docs/readme/panels/calendar.svg" width="100%" loading="lazy" alt="Calendar and daily schedule. Select a date to see business hours, subscription starts and expirations, and recorded collections.">
</picture>
</a>

<a href="docs/readme/panels/settings.svg">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/panels/settings-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/panels/settings.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/panels/settings-mobile.svg">
  <img src="docs/readme/panels/settings.svg" width="100%" loading="lazy" alt="Global and receipt settings. Save workspace locale, currency, timezone, date format, gym logo, Tax/GST ID, receipt prefix and hours per workspace.">
</picture>
</a>

<a href="docs/readme/panels/search.svg">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/panels/search-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/panels/search.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/panels/search-mobile.svg">
  <img src="docs/readme/panels/search.svg" width="100%" loading="lazy" alt="Global search and navigation. Ctrl+K opens quick search. Select a matching record and use Back or Forward to return through history.">
</picture>
</a>

<a href="docs/readme/panels/workspaces.svg">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/panels/workspaces-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/panels/workspaces.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/panels/workspaces-mobile.svg">
  <img src="docs/readme/panels/workspaces.svg" width="100%" loading="lazy" alt="Demo and Live. Demo contains resettable fictional records and Live holds operational records. Each workspace has its own saves and preferences.">
</picture>
</a>

<a href="docs/readme/panels/exports.svg">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/panels/exports-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/panels/exports.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/panels/exports-mobile.svg">
  <img src="docs/readme/panels/exports.svg" width="100%" loading="lazy" alt="CSV import, export and PDF generation. Preview CSV mappings with duplicate detection, commit atomically after a safety backup, and export formula-safe CSVs or branded PDFs.">
</picture>
</a>

| Shortcut | Native action |
| --- | --- |
| `Ctrl+K` | Open global search |
| `Ctrl+F` | Focus the current record filter or search |
| `Alt+Left` / `Alt+Right` | Navigate Back or Forward |
| `Esc` | Dismiss the current menu, popup or dialog |

<h2 id="native-gallery">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/chapters/chapter-02-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/chapters/chapter-02.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/chapters/chapter-02-mobile.svg">
  <img src="docs/readme/chapters/chapter-02.svg" width="100%" loading="lazy" alt="02 / Native gallery">
</picture>
</h2>

[![Native GymStack Dashboard with revenue, membership status and five renewal rows](site/assets/dashboard.webp)](site/assets/dashboard.webp)

<sub>Native JavaFX application · Shared page banner · Captured on Windows 11 x64 in Demo workspace</sub>

| People and plans | Subscriptions and collections |
| --- | --- |
| [![Members directory](site/assets/members.webp)](site/assets/members.webp) | [![Memberships directory](site/assets/memberships.webp)](site/assets/memberships.webp) |
| [![Trainer directory](site/assets/trainers.webp)](site/assets/trainers.webp) | [![Payments ledger](site/assets/payments.webp)](site/assets/payments.webp) |
| [![Plan catalog](site/assets/plans.webp)](site/assets/plans.webp) | [![Business reports](site/assets/reports.webp)](site/assets/reports.webp) |
| [![Payment receipt details](site/assets/receipt-details.webp)](site/assets/receipt-details.webp) | [![Operations attendance](docs/screenshots/operations-attendance.webp)](docs/screenshots/operations-attendance.webp) |
| [![Workspace settings](site/assets/workspace-settings.webp)](site/assets/workspace-settings.webp) | [![Workspace backups](site/assets/workspace-backups.webp)](site/assets/workspace-backups.webp) |

<details>
<summary>View the native walkthrough and operational details</summary>

<picture>
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/screenshots/operations-attendance.webp">
  <img src="site/assets/workflow.webp" width="820" alt="Native Demo workflow showing the directory, business reports, attendance and trainer schedules" loading="lazy">
</picture>

[Open the native workflow preview](site/assets/workflow.webp) · [Workspace backups](site/assets/workspace-backups.webp) · [Monthly collections](site/assets/revenue-month.webp) · [Activity history](site/assets/activity-history.webp) · [Subscription form](site/assets/subscription-form.webp) · [Daily schedule](site/assets/daily-schedule.webp) · [Workspace settings](site/assets/workspace-settings.webp)

</details>

<h2 id="system-design">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/chapters/chapter-03-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/chapters/chapter-03.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/chapters/chapter-03-mobile.svg">
  <img src="docs/readme/chapters/chapter-03.svg" width="100%" loading="lazy" alt="03 / System design">
</picture>
</h2>

<a href="docs/readme/system/architecture.svg">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/system/architecture-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/system/architecture.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/system/architecture-mobile.svg">
  <img src="docs/readme/system/architecture.svg" width="100%" loading="lazy" alt="System architecture. Native launcher starts the bundled Java 21 runtime and JavaFX UI. Domain services validate operations before writing through the local file store to separate Demo and Live saves.">
</picture>
</a>

### What the local store preserves

| Layer | Implementation |
| --- | --- |
| Desktop | The native launcher starts the bundled Java 21 runtime and JavaFX. Domain services enforce workspace permissions and validate trainer capacity, memberships, and fees. |
| SQLite | Schema v9 stores **Demo** in `demo.db` and **Live** in encrypted `gym.db`. Writes use transactions. Receipts retain their issuance snapshot, transaction currency, and sequence. |
| Backup and migration | The store creates rolling and manual backups with SHA-256 checksum verification. Migrated legacy `.ser` files are archived under `legacy/`. |

<details>
<summary>Default data directories</summary>

- **Windows** — `%LOCALAPPDATA%\GymStack\data`
- **macOS** — `~/Library/Application Support/GymStack/data`
- **Linux** — `$XDG_DATA_HOME/GymStack/data` or `~/.local/share/GymStack/data`

</details>

<a href="docs/readme/system/technology.svg">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/system/technology-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/system/technology.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/system/technology-mobile.svg">
  <img src="docs/readme/system/technology.svg" width="100%" loading="lazy" alt="Technology composition. Desktop uses Java 21, JavaFX and JNA; build and delivery use Maven Wrapper, jpackage CI and GitHub Actions; the showcase uses JavaScript, GitHub Pages and Playwright.">
</picture>
</a>

### Live access and recovery

<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/system/security-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/system/security.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/system/security-mobile.svg">
  <img src="docs/readme/system/security.svg" width="100%" loading="lazy" alt="Live access and recovery. Unlock encrypted storage before setting up the first Owner or signing in with a staff role. Owner password recovery uses a separate offline code from the database Recovery Key.">
</picture>

> The authentication flows below describe this checkout. The v2.0.0 download links point to the published packages.

- Unlock Live storage first. A new Live workspace requires first-time **Owner** setup. Verified older workspaces without staff accounts retain their records during enrollment. The **Owner** manages accounts, reports, backups, and encryption settings. **Front desk** opens attendance, renewals, and trainer schedules. **Trainer** sees the linked schedule.
- Live sessions lock after **30 minutes of inactivity** and expire after **12 hours**. The workspace can also be locked manually.
- The **Owner password recovery code** is displayed once and rotates after a successful password reset. An existing Owner can generate a code from the account menu after confirming their password. The **database Recovery Key** unlocks encrypted storage. Save both separately. Live SQLite storage uses ChaCha20-Poly1305 and a key protected by Windows DPAPI or a workspace passphrase.
- Browser Demo roles are simulated in the browser with fictional accounts. Use **Quick explore** or choose one of the fictional sample accounts shown on the Demo entry screen. Use the native application for encrypted Live records. **[Security and privacy](docs/SECURITY_AND_PRIVACY.md)**

<h2 id="install-and-setup">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/chapters/chapter-04-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/chapters/chapter-04.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/chapters/chapter-04-mobile.svg">
  <img src="docs/readme/chapters/chapter-04.svg" width="100%" loading="lazy" alt="04 / Install &amp; setup">
</picture>
</h2>

<a href="docs/readme/system/installation.svg">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/system/installation-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/system/installation.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/system/installation-mobile.svg">
  <img src="docs/readme/system/installation.svg" width="100%" loading="lazy" alt="Cross-platform installation. Download the package for Windows, macOS or Linux, verify SHA-256, install or extract, then open GymStack.">
</picture>
</a>

1. Download the package for your OS and architecture. **[Product download selector](https://taha-67.github.io/GymStack/#download)**
2. Verify the download against its matching `.sha256` file. **[Verification commands](INSTALL.md)**
3. On Windows, extract the whole portable folder and open `GymStack.exe`. On macOS, drag `GymStack.app` to Applications. On Linux, install the `.deb` or extract the `.tar.gz`. **[Platform-specific steps](INSTALL.md)**

<details>
<summary>v2.0.0 downloads, checksums and platform notes</summary>

#### Windows x64

[GymStack-Local-Setup.zip](https://github.com/Taha-67/GymStack/releases/download/v2.0.0/GymStack-Local-Setup.zip) · [SHA-256](https://github.com/Taha-67/GymStack/releases/download/v2.0.0/GymStack-Local-Setup.zip.sha256)

**Physical Windows 11 x64 + CI** (`windows-latest`). Windows 10 is the untested minimum. The EXE is unsigned and may trigger SmartScreen.

#### macOS Silicon (arm64)

[GymStack-2.0.0-macos-arm64.dmg](https://github.com/Taha-67/GymStack/releases/download/v2.0.0/GymStack-2.0.0-macos-arm64.dmg) · [SHA-256](https://github.com/Taha-67/GymStack/releases/download/v2.0.0/GymStack-2.0.0-macos-arm64.dmg.sha256)

**CI VM only** (`macos-latest`, **no physical Mac**). macOS 11+ is the untested minimum. The app is ad-hoc signed. See the installation guide for Gatekeeper instructions.

#### macOS Intel (x64)

[GymStack-2.0.0-macos-x64.dmg](https://github.com/Taha-67/GymStack/releases/download/v2.0.0/GymStack-2.0.0-macos-x64.dmg) · [SHA-256](https://github.com/Taha-67/GymStack/releases/download/v2.0.0/GymStack-2.0.0-macos-x64.dmg.sha256)

**CI VM only** (`macos-15-intel`, **no physical Mac**). macOS 11+ is the untested minimum. The app is ad-hoc signed. See the installation guide for Gatekeeper instructions.

#### Linux x64

[tar.gz](https://github.com/Taha-67/GymStack/releases/download/v2.0.0/GymStack-2.0.0-linux-x64.tar.gz) · [deb](https://github.com/Taha-67/GymStack/releases/download/v2.0.0/GymStack-2.0.0-linux-x64.deb) · [SHA-256](https://github.com/Taha-67/GymStack/releases/download/v2.0.0/GymStack-2.0.0-linux-x64.tar.gz.sha256)

**CI Xvfb only** (`ubuntu-22.04`, **no physical Linux**). Built on Ubuntu 22.04 LTS; Ubuntu 24.04 / Debian 12 / other distros untested.

#### Linux ARM64

[tar.gz](https://github.com/Taha-67/GymStack/releases/download/v2.0.0/GymStack-2.0.0-linux-arm64.tar.gz) · [deb](https://github.com/Taha-67/GymStack/releases/download/v2.0.0/GymStack-2.0.0-linux-arm64.deb) · [SHA-256](https://github.com/Taha-67/GymStack/releases/download/v2.0.0/GymStack-2.0.0-linux-arm64.tar.gz.sha256)

**CI Xvfb only** (`ubuntu-24.04-arm`, **no physical Linux**). Requires glibc 2.38+ (`OpenJFX 21` aarch64); other ARM64 distros untested.

Native Windows ARM64 packages are unavailable. See the [installation guide](INSTALL.md) for compatibility, release signing, and troubleshooting.

</details>

Use **Workspace** to switch between Demo and Live or open **Backups &amp; restore…**. Before upgrading an existing workspace, follow the **[upgrade guide](INSTALL.md#upgrade-an-existing-workspace)**.

<h2 id="project-documentation">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/chapters/chapter-05-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/chapters/chapter-05.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/chapters/chapter-05-mobile.svg">
  <img src="docs/readme/chapters/chapter-05.svg" width="100%" loading="lazy" alt="05 / Project documentation">
</picture>
</h2>

<a href="docs/readme/system/documentation.svg">
<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/system/documentation-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/system/documentation.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/system/documentation-mobile.svg">
  <img src="docs/readme/system/documentation.svg" width="100%" loading="lazy" alt="Project documentation covers installation, desktop design, release verification and visual provenance.">
</picture>
</a>

[Installation guide](INSTALL.md) · [Design notes](DESIGN.md) · [Security &amp; privacy](docs/SECURITY_AND_PRIVACY.md) · [v2.0.0 release notes](docs/releases/v2.0.0.md) · [v1.7.0 release notes](docs/releases/v1.7.0.md) · [Cross-platform readiness](docs/CROSS_PLATFORM_AND_COMMERCIAL_READINESS.md) · [Third-party notices and visual provenance](licenses/README.md)

<details>
<summary>Build and verify locally</summary>

Use a Java 21 JDK on Windows (`launch.cmd`) or macOS / Linux (`./launch.sh`). The Maven Wrapper resolves dependencies for developer builds.

```powershell
# Windows
.\mvnw.cmd verify
.\mvnw.cmd '-Dgymstack.desktopTest=true' verify
.\scripts\package-local-setup.ps1
```

```sh
# macOS / Linux
./mvnw verify
./mvnw -Dgymstack.desktopTest=true verify
./scripts/package-unix.sh
```

The product site and browser demo tests use Node.js 22.12 or later and Chromium.

```sh
npm --prefix tests/browser ci
npm exec --prefix tests/browser -- playwright install chromium
npm --prefix tests/browser test
```

[Cross-platform CI workflow](https://github.com/Taha-67/GymStack/actions/workflows/cross-platform.yml) · [Visual asset source](docs/readme/ASSETS.md)

</details>

The repository currently has no project-wide license. The notices provide terms and attribution for bundled third-party software, fonts and visual assets.

<picture>
  <source media="(prefers-reduced-motion: reduce) and (max-width: 700px)" srcset="docs/readme/still/brand/footer-mobile.svg">
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/readme/still/brand/footer.svg">
  <source media="(max-width: 700px)" srcset="docs/readme/brand/footer-mobile.svg">
  <img src="docs/readme/brand/footer.svg" width="100%" loading="lazy" alt="GymStack. The gym, in view.">
</picture>

[Product website](https://taha-67.github.io/GymStack/) · [Interactive demo](https://taha-67.github.io/GymStack/demo/) · [Latest release](https://github.com/Taha-67/GymStack/releases/latest)
