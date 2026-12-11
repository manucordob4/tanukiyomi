# Features from other forks

Features found in other Mihon forks and apps, and whether Tanukiyomi has them yet. Sources: **Y** =
[Yakuyomi](https://github.com/joyeli/Yakuyomi) (GPL-3.0), **U** = [mihon_img_upscale](https://github.com/HaoweiLi97/mihon_img_upscale)
(Apache-2.0), **T** = [Taihon](https://github.com/Saud-97/taihon) (Apache-2.0), **S** = [Spectra](https://github.com/shreyagarwal72/Spectra)
(GPL-3.0). Size is relative: small, medium or long.

Status: ✅ done (commit) · 🔄 in progress · 🔍 researching · ⬜ pending · ⛔ dropped

## Reader

| # | Feature | Src | Size | Status |
|---|---|---|---|---|
| 1 | Switch to webtoon automatically from the image shape | Y | small | ✅ ec7edbb604 |
| 2 | One-tap e-ink mode | Y | small | ✅ 52570fd887 |
| 3 | Fill mode and alignment in double pages | Y | small | ✅ 8dbd9eb75a (separate scale type and zoom start for spreads) |
| 4 | Vertical page inset in the pager | U | small | ✅ 0a2026e2cb |
| 5 | Page animation speed and scroll distance | T | small | ✅ 40b9b5929e |
| 6 | Webtoon side padding up to 40 % | T | small | ✅ c813a26014 |
| 7 | Resume at the last page seen, from History | T | small | ✅ f96d6da77a (SY already had it; finished chapters now start over) |
| 8 | Detect spreads cut in two from the seam | U | medium | ✅ f2826ee163 (shifts the pairs once per chapter; not seen on a real split spread, scorer unit-tested) |
| 9 | Ink filter | U | medium | ✅ e7ad859369 (GPU shader, Android 13+) |
| 10 | Better online page prefetch | U | medium | ✅ ee0633445a |
| 11 | Book page-turn animation (U's derives from closed ScrapeFun code: needs another source or our own) | U | medium | ✅ 0763981ecf, 6da0c72ef7, dfe7accfc5, 95ad0f978b (OpenGL paper curl; lit spine rotation as fallback) |
| 12 | Page thumbnails while dragging the slider (needs #54) | U | medium | ✅ ac2dae9da3 (only pages already loaded or downloaded) |
| 13 | Image upscaling with bundled models (MIT/BSD models only, GPU) | U | long | ✅ Anime4K Upscale CNN x2 (S) bundled as a WebGPU image filter, added from the high quality renderer's settings (needs that renderer, so Vulkan) |

## Library

| # | Feature | Src | Size | Status |
|---|---|---|---|---|
| 14 | Drag to reorder inside the grid | Y | medium | ⛔ manual order already lives in the reorder screen (19c44b682e); dragging in the grid clashes with long-press selection |
| 15 | Category header extras: sticky, own sort, rename, drag into another category | Y | medium | ✅ sticky 185ab66a7d, sort 782c536361, rename c598068eaa; dragging into another category ⛔, "Move to category" covers it |
| 16 | Remember the last categories when adding an entry | Y | small | ✅ 1be601871c |
| 17 | Switch to turn off pull to refresh | Y | small | ✅ 653e073b00 |
| 18 | Saved library searches | Y | small | ✅ 181b081028 (overflow menu; the query is its own name) |
| 19 | Daily reading statistics | Y | small/medium | ✅ 2f71d31346 (a chapter counts on the day it was last read) |
| 20 | "Also delete the files" when removing a local entry | Y | small | ✅ 4595863049 (local source folders only; Files tab comics are never deleted) |
| 21 | Filter the library by source, orphaned ones included | T | medium | ✅ 0f33bf5cbe |
| 22 | Orphaned source badge | T | small | ✅ c2b64e7738 |
| 23 | Tap the toolbar title to search | T | small | ✅ 0475605620 |
| 24 | Latest chapter written on the cover | T | small | ✅ 8459e8351a (Taihon writes it only on global search covers, which #36 already does) |

## Browse and search

| # | Feature | Src | Size | Status |
|---|---|---|---|---|
| 25 | Browse filter: in library / started / details fetched | Y | medium | ✅ 245ffde27a |
| 26 | Long-press menu in browse | Y | small | ✅ 1c2519a3bf (add/remove, select, hide; also in global search and feeds) |
| 27 | Offline snapshot of a source's list | Y | medium | ✅ 7c342ef506 |
| 28 | Fetch details of a filtered list in the background | Y | medium | ✅ 1bf6545f21 |
| 29 | Per-source anchor with a background crawl | Y | long | ✅ 9fb2701800 (mark the newest Latest entry; 5 pages a batch, 2 min apart, into the offline list, trimmed at the anchor) |
| 30 | Ban-safe pacing with random jitter | Y | small | ✅ 8f800bcbca |
| 31 | Hide "recently used" and local source; open Latest by default | Y+T | small | ✅ d86f8e9f3b |
| 32 | Floating search in browse | Y | medium | ✅ 9862412002 |
| 33 | Jump to a page in browse | U | small | ✅ e504f00fd3 (not for E-Hentai, the local source or snapshots) |
| 34 | Multi-select in browse, then download all | U | small | ✅ b735d8700a |
| 35 | Global search survives a broken extension | U | small | ✅ 06a563ef5c |
| 36 | Chapter count and latest chapter in global search | T | medium | ✅ 8459e8351a (opt-in) |
| 37 | Search matches every kind of apostrophe | T | small | ✅ 0e5437b0bb |
| 38 | Settings and uninstall in a source's long-press menu | T | small | ✅ 6897b235f3 |
| 39 | Hide the extension update badge | T | small | ✅ 0cebcffd9f (navigation bar only) |

## Entry screen

| # | Feature | Src | Size | Status |
|---|---|---|---|---|
| 40 | Refresh chapters every time an entry opens | Y | small | ✅ 3a9eed2caf (opt-in) |
| 41 | Choose whether the description opens expanded | Y | small | ✅ abf1e7e3ac (on by default, as on tablets before) |
| 42 | Jump buttons in the chapter list | T | small | ✅ 2e2596425c |
| 43 | Tap the title to scroll to the top | T | small | ✅ 46ece536fd |
| 44 | Continue chip next to the description | T | small | ✅ 72b313619f |
| 45 | Fix for blank covers (software rendering) | T | small | ✅ 8ea801d4db (opt-in) |

## Downloads and storage

| # | Feature | Src | Size | Status |
|---|---|---|---|---|
| 46 | Prefetch page lists of the next 3 queued chapters | T | small | ✅ 6051bb2163 |
| 47 | More concurrency: update 10, global search 10, pages 30 | T | small | ✅ 0fa572f68f |
| 48 | Drop the large-queue warnings | T | small | ✅ feaa1b037c |
| 49 | Natural sort of downloaded chapter files | T | small | ✅ 661ea09a8f |
| 50 | Download folders by category | U | medium | ✅ a959a7d971 (new series only; existing ones keep their folder) |
| 51 | Random hash in CBZ files | U | small | ✅ 0a9d5a246b |
| 52 | Fix CBZ name collisions | U | small | ✅ 1d09a36216 (a chapter whose name another of the entry shares is saved under its hashed name; lookups already accept it) |
| 53 | Queue keeps failures, retry per item, pause all | U | medium | ✅ d5b1c8b837 (failures and pause all already existed; adds retry per item) |
| 54 | CSTR chapter format | U | long | ✅ 331cf0f1d5 (read-only: local source, Files tab and shares; a page split into strips reads as one page per strip) |
| 55 | "Files" tab: local comic browser | U | long | ✅ Files tab: a folder opens as an entry whose comics are its chapters (the local source entry inside its folder); first-page thumbnails and covers |
| 56 | Read remote comics over WebDAV or SMB | U | long | ✅ Files tab roots: ZIP/CBZ pages fetched by byte range, other formats downloaded whole; passwords in the Keystore; SMB through smbj (+1.3 MB APK) |
| 57 | Chapter sync to WebDAV or OneDrive | U | long | ✅ a45738c1c8 (WebDAV only: downloaded CBZ chapters upload to the backup server and download from it when already there; OneDrive dropped, it needs an Azure app registration) |

## Backups

| # | Feature | Src | Size | Status |
|---|---|---|---|---|
| 58 | Automatic backup every 3 hours, keep up to 100 | T | small | ✅ b8d915bd9b |
| 59 | Drive folder browser | T | medium | ✅ b686e75481 (restore or delete the app's own Drive backups; not tested with a signed-in account) |

## Capture

| # | Feature | Src | Size | Status |
|---|---|---|---|---|
| 60 | Built-in browser that saves pages as a local chapter | Y | long | ✅ Browser on More: saves the page's original images (review grid, series and chapter from the title) as a CBZ in the local source; not screenshots, so canvas-drawn pages are out |
| 61 | Save WebView cookies when leaving it | Y | small | ✅ e21c9b7942 |

## Design (Material 3 Expressive)

| # | Feature | Src | Size | Status |
|---|---|---|---|---|
| 62 | Compact bottom bar, icons only | Y | small | ✅ 2c4367ac41 |
| 63 | "Tanukiyomi" badge on the app's own settings | T/Y | small | ✅ cc87842ae3 |
| 64 | Expressive motion and haptics | S | small | ✅ d8b8772530 (expressive motion scheme; ticks on switches and navigation taps) |
| 65 | Tap sounds | S | small | ✅ a9d9541d10 (system click; dialogs and sheets stay silent) |
| 66 | Expressive shapes (squircle) | S | small | ✅ d8b8772530 (rounder theme shapes; covers keep theirs) |
| 67 | Button groups, split button, slider with ticks | S | medium | ✅ f937abafd7 (button groups in the reader settings; sliders already show ticks) |
| 68 | Better sliders (from ImageToolbox) | S | medium | ✅ f038f21cd3 (step buttons beside every settings slider) |
| 69 | Full settings restyle | S | long | ✅ 62239b96eb (grouped rounded cards; icons in coloured circles on the main screen) |
| 70 | Expressive loading indicator and skeletons | S | small | ✅ 6bfb4ceb6b, ab8c9c5eba (loading indicator, shown only after 400 ms; skeletons dropped: local data loads too fast for them) |
| 71 | Expressive header | S | medium | ✅ f3862d4a98 (settings screens) |
| 72 | Floating navigation bar | S | long | ✅ a8b423378c, d5dfdd8d2f (bottom capsule on phones and tablets, over the content; reader actions too, e5ae1f530d) |
| 73 | Blur under the bars | S | small | ⛔ d5dfdd8d2f, removed in f9ce5ac3ba (looked wrong in landscape) |
| 74 | Blur behind sheets and dialogs | S | medium | ✅ 7a850534bb (blurred in the app, as the Tab S9 has no window blur; dark scrim below Android 12) |
| 75 | Cover to entry screen transition | S | medium/long | ✅ 0e9adc5477 (entry screen zooms out of the tapped cover once loaded; shared cover dropped: the entry screen has no cover while it loads) |
| 76 | "Continue reading" carousel | S | small/medium | ✅ 50a1e9488e (top of History) |
| 77 | Variable fonts | S | medium | ✅ c37ecb9113 (Google Sans Flex, +1.8 MB APK) |
| 78 | Animated launch screen | S | small | ✅ 62fc0922c2 |
| 79 | Choose the app icon | S | small | ✅ a273b3fd1c (four backgrounds of the same tanuki; home screen shortcuts must be added again once) |
| 80 | Feature guide on first launch | Y | medium | ✅ f26c05cbe9 |

## Infrastructure

| # | Feature | Src | Size | Status |
|---|---|---|---|---|
| 81 | Better updater: resumable download, SHA check, background check, silent install | S | medium | ✅ 46f6f81df6 (daily check not tested on device: debug builds have no updater) |
| 82 | Quick Settings tiles: incognito, update library, pause downloads | S | small | ✅ ecce8aa077 |
| 83 | Configurable widget | S | medium | ✅ 577367192c (home screen widget: updates or continue reading) |
| 84 | Live Update notifications for downloads and backups | S | small | ✅ 10b24359d0 |
| 85 | Native crash report | Y | small/medium | ✅ 21d96734de |
| 86 | Diagnostic log | Y | medium | ✅ d12f90a249 (adds memory and process exit reasons to the existing dump) |
| 87 | Clean up orphaned download folders | S | medium | ✅ 28fbe3942c (SY's hidden cleanup, fixed and shown again) |
| 88 | Sharpen and re-encode saved pages as WebP | S | small | ✅ d74ea4495c |

## Fixes

| # | Feature | Src | Size | Status |
|---|---|---|---|---|
| 89 | Fast scroller crash with no visible item | Y | small | ⛔ not needed: our fast scroller already handles it |
| 90 | Cancel stale decodes in the reader | Y | small | ✅ e0c239bc3d |
| 91 | Cover as the background of the entry screen, opened from the library | own | medium | ✅ 81a01e1777 |

## Expressive redesign

| # | Feature | Src | Size | Status |
|---|---|---|---|---|
| 92 | Grouped rounded cards beyond settings | own | medium | ✅ a68da034b2, c840120799, fb7ace30ad, 4965874d30, 4ba787a580, e73e321c36 (More, About, history, updates, sources, extensions) |
| 93 | Large collapsing titles on secondary screens | own | small | ✅ 47b1215ff4, c840120799 (stats, categories, about) |
| 94 | Pill tabs | own | small | ✅ 44e2278ba4 |
| 95 | Wavy progress for single indicators | own | small | ✅ 8b0c6e59d8 (not in download rows) |
| 96 | Filled rounded dropdowns in the reader settings | own | small | ✅ bb608019a7, 3468f8b1ab |
| 97 | Expressive motion: reader menu, tab switch, empty states | own | small | ✅ 3d8e810b08, 9fa760f64f, c58c1a6cc9 |
| 98 | Readable width on wide windows and airier chapter rows | own | small | ✅ 064bab1c54, 35e4cde466, eac4a2bb1a |
| 99 | Scrolling and entry-opening performance | own | small | ✅ 8128cf7d75, b25fc9f5e0, d993250a40, 0e9adc5477, f07cf53b57 |
