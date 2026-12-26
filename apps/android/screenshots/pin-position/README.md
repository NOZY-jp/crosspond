# Android positioned pin and reorder screenshots (issue #7)

Captured on the API 34 emulator (`miroyaApi34`, x86_64, 1080×2400 at 420 dpi,
light theme) with the debug APK built from this branch, running the offline
demo workspace (`--ez demo true`, Bots collapsed so Pinned, P0, Mobile and
Chats are on screen).

The drags are real long-press drags injected with `input motionevent`
(`DOWN`, `MOVE`…, `UP`); the POST drops went through the shared Rust core's
`movePin`, `pinSessionAt` and `placeSession`. The observed orders below are
the workspace state read back from the app after each drop.

Before (seed state): Pinned = **Streaming veil**, **Model picker**; P0 =
**Tool group header colors**, **Durable Object**; Mobile = **Transcript
scroll**, **Keyboard avoidance**.

- `01-home-before.png` — Home with Pinned, P0 and Mobile as seeded.
- `02-drag-reposition-pinned.png` — **Streaming veil** lifted out of Pinned
  and dragged past **Model picker**; the row is elevated and the primary
  insertion line marks the slot after **Model picker**.
- `03-pinned-after-reorder.png` — after the drop (`movePin`), Pinned is
  **Model picker**, **Streaming veil**.
- `04-pin-to-middle-drag.png` — **Tool group header colors** dragged from P0
  into Pinned between **Model picker** and **Streaming veil**; the lifted card
  and insertion line show the middle slot.
- `05-pinned-middle-after.png` — after the drop (`pinSessionAt`), Pinned is
  **Model picker**, **Tool group header colors**, **Streaming veil** and P0
  has left with only **Durable Object**.
- `06-place-section-drag.png` — **Durable Object** dragged from P0 into Mobile
  between **Transcript scroll** and **Keyboard avoidance**.
- `07-section-middle-after.png` — after the drop (`placeSession`), Mobile is
  **Transcript scroll**, **Durable Object**, **Keyboard avoidance**.
- `08-reorder-sheet-drag.png` — Pinned's **Reorder pinned** sheet (the old
  up/down button sheet replaced by drag handles); **Streaming veil** is lifted
  with the insertion line above **Model picker**.
- `09-reorder-sheet-after.png` — the sheet after the drop (`movePin`):
  **Streaming veil**, **Model picker**, **Tool group header colors**; the Home
  Pinned group shows the same order behind the sheet.

The demo workspace is re-seeded on every launch (`DemoHost`), so a killed-app
relaunch cannot show the placed order; the instrumented test
`PositionedPinTest` drives the same positioned drops against the real demo
core and reads the order back from the resynced workspace snapshot.
