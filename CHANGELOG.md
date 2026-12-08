# Changelog

OtakuTV follows [Semantic Versioning](https://semver.org/). The launcher's `versionName` carries the OtakuTV
version (`0.3.0-otakutv`); it is based on Clean Your TV launcher 3.5.

## [0.3.0] - 2026-12-08

### Added

- `focus_scale` (100 to 130): how much the focused app grows; the others shrink to leave it room.
- `glass_jelly`: the focus highlight stretches along its move with the spring's speed (up to 14 %) and settles
  back, a liquid-glass feel that only scales the cached highlight.
- `dock_frost` also frosts the round buttons of the top bar at rest (not the VPN badge); focused, they keep their solid
  white.

### Changed

- The example theme uses `single_row` with `dock_band_all`: one frosted band across the screen instead of a framed
  first row over an unframed second one, and no vertical moves, which dropped 34 to 61 % of frames on the Mi Box 3.

Janky frames on the Mi Box 3, focus moving along the whole row and back, second run after a theme push: 3 to 6 %
with the single row, `focus_scale` 118, the frosted buttons and `glass_jelly` (single runs of 5.4 %, 6.3 % and 2.9 %
as each was added: within run-to-run noise, so none of them measurably costs frames).

Not done: refracting the wallpaper behind the moving highlight (feasible in principle on this box, not built or
measured), a moving specular highlight, and smooth vertical scrolling in grid layouts (the single row avoids it).

## [0.2.0] - 2026-12-07

### Added

- `dock_frost`: the dock as frosted glass over the picture behind it, inspired by Apple's glass. The wallpaper
  player makes a 160x90 blurred, slightly saturated copy of each picture while it decodes it, off the UI thread.
  The dock renders blur, veil and lit edge once into one bitmap, keeps that bitmap while the grid scrolls, and
  takes the next picture's glass once a slide is over. Janky frames on the Mi Box 3 (Mali-450, OpenGL ES 2.0),
  same build, two runs each:

  | | `dock_frost` off | `dock_frost` on |
  |---|---|---|
  | Focus moving left and right | 13.2 %, 11.1 % | 7.0 %, 2.5 % |
  | Focus moving up and down | 61.0 %, 37.5 % | 55.7 %, 33.6 % |
  | At rest, a picture sliding in every 6 s | | 4.0 %, 4.0 % |

  Moving up and down drops many frames with or without the glass on this box. Tried and dropped: drawing the
  layers every frame (27 % left and right, 80 % up and down), a cross-fade of the glass (42 % at rest), and
  swapping it as the slide starts (80 % at rest).

### Changed

- With `wallpaper_rotation_seconds`, the next picture waits while the remote is in use (2.5 s after the last key).
  Before this, navigating while pictures changed every 6 s dropped 9.4 % of frames on the Mi Box 3.

### Not taken

- `advanced_effects` (lifted tiles with a shadow) tripled the dropped frames on the Mi Box 3 (32.5 %); the OtakuTV
  example theme leaves it off.
- The Flutter library liquid_glass_widgets: the launcher is native Java, and its refraction needs a GPU the Mi Box 3
  does not have.

## [0.1.0] - 2026-11-18

First release, tested on a Xiaomi Mi Box 3 (MIBOX3, Android 9, firmware PI.3934).

### Added

- **Launcher**
  - `wallpaper_rotation_seconds` (5 to 86400): rotate wallpapers every few seconds. Overrides
    `wallpaper_rotation_minutes` when set; the wallpaper player keeps its own timer while Home is visible.
  - `wallpaper_transition`: `fade` (900 ms crossfade) or `slide` (800 ms sideways slide) between rotated
    pictures; `none` is the default and keeps the old instant change. Measured on the Mi Box 3 at 6 s with
    `slide`: 0 janky frames in 24 s.
  - Two-line captions: a `captions.txt` name written `Latin | 日本語` shows the second part on a smaller,
    softer line under the first.
  - `header_weather`: the Weather add-on's current reading (icon, temperature, sky) under the date, read every
    minute from the add-on's provider. Home still has no network permission.
  - Inter as the interface font (SIL OFL 1.1).
- **Weather add-on**: a periodic job (30 minutes, network required) keeps the current reading fresh, and a
  read-only provider (`io.github.sumyabazar1.weather.header`) hands it to the launcher.
- **Mi Box 3**: a tested debloat list (`docs/otakutv/xiaomi-mi-box-3-debloat.txt`) and the network and memory
  audit behind it (`docs/otakutv/AUDIT-mibox3.md`).
- `tools/otakutv-privacy.ps1`: crash reports to Google off, AdGuard DNS as Private DNS, system animations at
  0.5×, with `-Undo`.
- Documentation: README in English and French, install guide in both languages, example theme.

### Changed

- Launcher `versionCode` 15, `versionName` `0.1.0-otakutv`. It installs over Clean Your TV 3.5 built with the
  same debug key and keeps its settings.

### Known limits

- The launcher APK is about 994 KB with Inter, above Clean Your TV's 576 KB size gate.
- The application id is still `com.gathin.tvhome`, so OtakuTV replaces Clean Your TV's launcher rather than
  installing beside it.
- The ad-blocking DNS blocks ad networks but not app analytics such as Firebase Crashlytics.
