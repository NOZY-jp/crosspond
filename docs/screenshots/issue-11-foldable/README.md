# Issue #11 — foldable / large-screen hinge awareness and session continuity

Captured on a local `zeron-fold` AVD created from the SDK's
`pixel_9_pro_fold` device and `system-images;android-36;google_apis;x86_64`
(Android emulator 37.2.12.0, headless `-no-window -gpu swiftshader_indirect`).
The AVD has one hinge sensor at `1038-0-0-2152`; the emulator console exposes
`adb emu fold`, `adb emu unfold`, and `adb emu posture <1..5>` (1 closed,
2 half-opened, 3 opened, 4 flipped, 5 tent).

Postures captured:

- **Unfolded / open**: 2076×2152 at 390 dpi (~851×883 dp), vertical hinge at
  x=1038 px.
- **Folded phone**: 1080×2424 at 390 dpi (~443×994 dp), outer display.
- **Landscape half-opened (tabletop)**: 2152×2076 at 390 dpi, horizontal
  hinge.
- **Normal tablet / open phone** viewports are not separate physical
  devices here; the unfolded and folded states above cover them.

Demo fixture used for chat screens: `--ez demo true --ez fast true --es route
chat:chat-veil`, system light theme. The `before-*` images come from the branch
base `5cdbfeec8`, built in a detached throwaway worktree; the `after-*` images
come from this branch.

## Hinge awareness

| Layout | Before | After |
|---|---|---|
| Unfolded chat (sidebar + session split around the vertical hinge) | ![before](before-unfolded-hinge.png) | ![after](after-unfolded-hinge.png) |
| Unfolded companions inspector (session left, inspector right, hinge clear) | — | ![after](after-unfolded-inspector.png) |
| Landscape half-opened tabletop (panes kept above the horizontal hinge) | ![before](before-tabletop.png) | ![after](after-tabletop.png) |

In the before captures the main pane spans the centre of the unfolded display
and crosses the hinge; in the after captures every pane stays on one side of
the folding feature (the inspector capture puts the session on the left and the
companions inspector on the right).

## Fold/unfold continuity (transcript scroll + composer draft)

Start unfolded, scroll away from the tail, type `fold-draft-11`, then fold.

| State | Before | After |
|---|---|---|
| Unfolded, scrolled + draft | ![before](before-continuity-unfolded.png) | ![after](after-continuity-unfolded.png) |
| Folded to phone | ![before](before-continuity-folded.png) | ![after](after-continuity-folded.png) |
| Unfolded again | — | ![after](after-continuity-reunfolded.png) |

Before the fix, the folded phone jumps to the tail while keeping the draft text;
after the fix, the same older transcript position and `fold-draft-11` survive
the fold and unfold.

## Phone posture

| Surface | After |
|---|---|
| Folded phone sessions | ![after](after-phone-sessions.png) |

## Simulation limits

The hinge is emulated by the foldable AVD's hinge sensor and emulator posture
commands, not physical hardware. That exercises AndroidX `FoldingFeature` bounds
and fold/unfold activity reconfiguration on the emulator, but it does not prove
behaviour on a specific OEM hinge (e.g. occlusion width, Duo postures, or
multi-window on a real device). The local AVDs initially present were phones
only (`Pixel_9_Pro`, `miroyaApi34`, `Minhaya_Play_Android14`), so the foldable
AVD was created locally for these captures and is not part of the repository.
