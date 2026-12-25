# Local emoji artwork pack (chat only)

Drop a **licensed** PNG pack here as `uXXXX.png` /
`uXXXX_YYYY.png` (uppercase hex code points joined by `_`,
e.g. `u1F600.png`, `u2764_FE0F.png`, `u1F1EE_1F1F6.png`).
The chat renderer (message text, long-press reaction bar,
reaction badges) picks the most specific file first, then the
sequence without VS16, then the base code point. Nothing else
in the app uses this pack, and no artwork is downloaded.

Apple Color Emoji artwork is copyrighted by Apple. The public
extractions inspected on 2026-12-25 (lzcapp/Emoji-PNG,
Keinta15/Magisk-iOS-Emoji, PoomSmart/EmojiFonts) do not grant a
licence to redistribute Apple's artwork (the MIT licences there
cover scripts/module code only), so no Apple artwork is bundled
in this repository. Only add artwork you have the rights to
distribute. Without a pack, chat emoji render with the bundled
open Noto Color Emoji font.
