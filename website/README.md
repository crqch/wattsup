# watts up showcase website

A self-contained static site for the watts up open-source Android app and project. No build step,
no external CDNs, no trackers and no third-party assets.

## Preview locally

From the repository root:

```bash
python3 -m http.server 8080 --directory website
# open http://localhost:8080
```

Opening `website/index.html` directly also works. Fonts, icons, styles, scripts and screenshots use
relative paths. The compact live counter needs network access to `https://wattsup.crqch.dev`; when
that request fails the strip resolves to a quiet offline state with no invented numbers.

## Design

The page mirrors the current app direction rather than the earlier showcase layout:

- Plus Jakarta Sans (400 to 800) with JetBrains Mono for labels, matching the app type system.
- Warm paper, ink and electric volt, with a full light and dark theme. Dark mode lifts the paper
  sheet to `#131611` over a pure black field with `#1C2019` and `#252A21` elevated surfaces so the
  inverse bottom radius stays visible, matching the app fix.
- Soft radial glows only. No ring line artwork and no decorative dot or status indicators anywhere.
- A paper sheet with inverse bottom radius over a black lower field, echoing the app's Home and
  Settings shells.
- Real app screenshots inside contained phone frames. Image screens use fixed aspect ratios with
  `object-fit: cover` inside `overflow: hidden` frames, stages keep generous padding and nothing
  overlaps the copy at any viewport width.
- Plain text labels, compact fact rows and an expandable technical details drawer instead of pills,
  numbered badges, feature chips or indicator markers.

## What the page covers

- Sticky header with wordmark, four section links (`counting`, `achievements`, `progress`,
  `privacy`), a GitHub link, the light/dark switch and a mobile menu.
- Hero focused on the hook and one-click conversion: short summary, direct universal full-edition
  APK download CTA, source button, compact platform meta, a single app phone with no caption overlay,
  and a slim live-counter strip underneath.
- No separate "what it does" intro block. The page goes straight into four concise feature rows
  plus a floor-setup explainer band:
  - `counting`: outcome-focused copy on hands-free counting, relaxed/balanced/strict sensitivity
    presets, the get-ready countdown, holding finish for 1.5 seconds, the draggable finish drawer
    and manual `+1`, alongside the active workout screenshot. A dark floor-setup band explains
    where the phone goes with a heading-free counting guide diagram and the updated floor-setup
    copy.
  - `achievements`: profile name and circular pinch/drag photo crop, the three draggable profile
    tabs, `earned X out of Y available`, distilled progressive streak/daily/lifetime track cards
    with a connected milestone rail, dense earned badge rows, hidden easter eggs, associated
    sessions and the manual-accept celebration, plus private streak-freeze restores. The visual shows the profile achievements phone with the earned
    count and streak-freeze callout.
  - `progress`: at-a-glance totals, the 15-week progress heatmap (intensity scaled to the best
    day), day-one chick badge, day-drawer achievements with descriptions, list/progress history,
    widget sizes and week-start choice. The visual stacks the progress tab phone, a zoomed
    chick-cell callout card reading `day one / your first tracked day.` and the wide widget render.
    No changelog-style "3D depth" copy.
  - `privacy`: short outcome copy about on-device frames, local storage, JSON and Google Drive
    backups and opt-in sharing, with a `technical details` accordion for Kotlin, Compose, CameraX,
    ML Kit, Room, DataStore, `drive.file`, Bun and SQLite that animates height and opacity smoothly
    on open and close, stays interruptible mid-transition and respects reduced motion. A 2x2 bento shows big `0`
    accounts, big `0` ads or trackers, `JSON` backups and an off-by-default global counter toggle.
  - The counting phone stage has a brighter volt ambience, a stronger outer edge and a `1px` light
    ring so the dark hardware reads against its dark card.
- Download section split into two side-by-side edition cards so visitors can choose before
  downloading:
  - Full edition: front camera counting, countdown and hold-to-finish, heatmap, history, widget and
    backups, `Android 8.0+ / ~41 MB` metadata, volt primary button.
  - Lite edition: manual `+1` counting, no camera permission or camera libraries, tiny universal
    APK, `Android 8.0+ / ~2.9 MB` metadata, outlined button.
  - The hero, mobile menu and edition buttons download the universal APKs directly from GitHub
    Releases, while the all-releases link and footer still point at the releases page. Download
    anchors are marked with `data-download="full"` or `data-download="lite"` so the release workflow
    can update them without touching other links.
  - The versioned APK URLs are kept current by `.github/workflows/update-website-downloads.yml`.
    On `release: published` (or a manual `workflow_dispatch` run with an optional tag), it runs
    `.github/scripts/update-download-links.mjs`, checks the release has
    `wattsup-<version>-full-universal.apk` and `wattsup-<version>-lite-universal.apk`, rewrites the
    marked direct links in `website/index.html`, and commits the change to `main`.
- Inverse bottom-radius finish to the paper sheet, then the dark download section and minimal dark
  footer. The footer contains navigation, project links, copyright, GPL-3.0 licence and a `Built by
  Michał Kosior` credit linking to https://crqch.dev/.

## Live counter in the hero

The count is a quiet strip directly below the hero, inside the hero section. The first configuration
line near the top of `script.js` is:

```js
const API_BASE = "https://wattsup.crqch.dev";
```

When `API_BASE` is non-empty the page:

- fetches `<API_BASE>/api/v1/global` for the latest real snapshot
- opens an `EventSource` for `<API_BASE>/api/v1/stream` and listens for `snapshot` events

State rules:

- **Connecting:** before real data arrives, the strip shows `…` placeholders with a soft loading
  pulse and `connecting… / checking the live counter`. No invented numbers are shown.
- **Snapshot only:** if the fetch succeeds before the stream, real totals and today count are
  shown with the plain status `snapshot`.
- **Live:** only after a real `snapshot` event arrives from the event stream does the status read
  `live` with the updated time. The hosted counter starts at a real total of 0 until opted-in
  workouts arrive; 0 is shown as a real live value.
- **Stream drop:** the last real snapshot stays on screen with `reconnecting…` and a
  `last snapshot / ...` note while `EventSource` retries automatically.
- **Unreachable:** if neither the fetch nor the stream can reach the server, the strip keeps the
  `…` placeholders and switches to `offline` and `live counter unavailable`. No fake live state
  or sample totals appear.
- **No JavaScript:** the static markup keeps the placeholders and shows a small note to enable
  JavaScript for the live count.

`today` follows the server's UTC day. The numbers count up with an ease-out tween and stop
animating under `prefers-reduced-motion`. A snapshot fetch is retried every 15 s when the first
request fails while the stream keeps retrying, and a 9 s safety timer resolves a stalled connection
to the offline state.

To disable the live values, set `const API_BASE = "";`. The strip then shows `offline` and
`counter not configured` with placeholders only.

## Theme

Light is the default when no preference is stored and the system is light. A saved click in the
header toggle (key `wattsup-site-theme` in `localStorage`) overrides the system. With no saved
choice the page follows `prefers-color-scheme` and updates if the system changes. The base theme
transition uses 300 ms, matching the app's crossfade duration.

## Accessibility, motion and performance

- Semantic landmarks, one `h1`, ordered section headings, alt text for every screenshot and a skip
  link.
- Open Graph and Twitter card metadata use absolute URLs and include image alt text
  (`og:image:alt`, `twitter:image:alt`), alongside a canonical link and `theme-color`.
- Visible `:focus-visible` rings, keyboard-operable mobile menu with Escape and focus return,
  labelled switch semantics for the theme toggle, and a keyboard-operable animated `<details>`
  accordion for technical details.
- Contrast-checked text tokens in both themes.
- `prefers-reduced-motion` removes transitions, reveal motion, loading pulses and count-up tweens.
- Bundled fonts on http(s) are preloaded; the page waits for the used faces before first paint, with
  a safety reveal, so measured layout shift is 0. Skipped under `file://` where font preloads hit
  CORS; fonts still load from local `@font-face` rules.
- Images reserve space from width and height attributes. Phone screens use fixed aspect ratios inside
  clipped frames so screenshots never spill out.
- With JavaScript unavailable, all content stays visible and the counter shows placeholders with
  its no-script note.

## Files

```
website/
├── index.html                  semantic markup, inline SVG symbols and copy
├── styles.css                  light and dark tokens, layout, phone frames and motion
├── script.js                   theme, mobile menu, reveal and compact live strip
├── README.md                   this file
├── assets/
│   ├── icon.svg                app icon from the repository root, used as the favicon
│   ├── LICENSE.txt             GPL-3.0 licence for the project
│   ├── fonts/                  Plus Jakarta Sans 400/500/600/700/800 + JetBrains Mono 500/700
│   │   └── licenses/           OFL licence texts for both font families
│   └── img/                    seven app screenshot PNGs plus the social preview image
└── previews/                   headless Chromium captures (desktop 1440, mobile 390)
```

The originals in `docs/screenshots/` are untouched. The site uses current `ScreenshotTest` renders
(`app/build/outputs/roborazzi/`) plus derived crops. The phone screenshots include a 56 px status-bar
inset at the top, created by extending each render's top row so the mockup content clears the
rounded screen corners. The derived crops are the zoomed chick cell and the heading-free counting
guide diagram:

| Site asset | Source | Used for |
| --- | --- | --- |
| `assets/img/home-light.png` | Roborazzi `04-home-light.png` + status-bar inset | hero phone |
| `assets/img/workout-counting.png` | Roborazzi `07-workout-counting.png` + status-bar inset | counting feature |
| `assets/img/profile-achievements.png` | top 1830 px of Roborazzi `24-profile-achievements.png` + status-bar inset | achievements feature |
| `assets/img/history-heatmap.png` | Roborazzi `18-history-heatmap.png` + status-bar inset | progress feature |
| `assets/img/chick-zoom.png` | crop of `history-heatmap.png` around the chick cell | first-day callout |
| `assets/img/widget-wide.png` | `docs/screenshots/20-widget-heatmap.png` | progress feature |
| `assets/img/counting-guide.png` | crop of `docs/screenshots/19-face-distance-guide-dark.png` (diagram only, heading removed) | floor-setup band |
| `assets/img/social-preview.png` | `docs/promo/social-preview.png` | Open Graph and Twitter card image |

Phone frames are slimmed to a 6 px bezel with concentric radii. Icons, the privacy bento cards and
the opt-in toggle graphic are drawn in CSS or inline SVG.

## Preview captures

Captured from the final site in headless Chromium at 1440 x 1000 and 390 x 844 against the hosted
counter, with no console errors, no failed requests, no horizontal overflow and no mockup/copy
overlap.

| File | View |
| --- | --- |
| `previews/desktop-light.png` | full page, 1440 px, light theme, live strip |
| `previews/desktop-dark.png` | full page, 1440 px, dark theme, live strip |
| `previews/desktop-light-hero.png` | first viewport, 1440 x 1000, light, includes live strip |
| `previews/desktop-dark-hero.png` | first viewport, 1440 x 1000, dark, includes live strip |
| `previews/mobile-light.png` | full page, 390 px, light theme, live strip |
| `previews/mobile-dark.png` | full page, 390 px, dark theme, live strip |
| `previews/mobile-light-hero.png` | first viewport, 390 x 844, light |
| `previews/mobile-dark-hero.png` | first viewport, 390 x 844, dark |

The live values in the captures are whatever the hosted API returned during capture. If the server
is unreachable, recapture shows the quiet offline state instead.
