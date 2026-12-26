# Issue #8 — Android transcript bot-thread chips

Android's `SessionScreen` now feeds the open bot conversation's scoped
`ListBotThreads` rows to the shared Rust layout engine through
`TranscriptState.setBotThreads` (`setBotThreads` FFI), matching iOS
`SessionViewController.pushBotThreadsToTranscript`. Each chip sits at the foot
of the reply that handed the thread out and opens its child chat through the
existing `zeron-chat://open?id=…` link. The list is scoped per chat and replaced
with an empty list for chats without one, so switching chats never leaves a
previous chat's chip behind.

The demo bot conversation `chat-atlas` now carries the turns its demo thread
ledger names (`turn-atlas-0/1/2`), so demo mode exercises the same FFI path end
to end.

All captures are from the Android emulator `Pixel_9_Pro` (API 36, x86_64,
1280×2856 at 480 dpi), debug build, demo mode, light theme.

- `before-chat-atlas.png` — the same demo transcript and thread ledger on
  `main` before the Android call to `setBotThreads`: replies show no chips.
- `after-chat-atlas.png` — after the wiring: `Earlier row audit Done`,
  `Diff the two rows` (running spinner), and
  `Regression sweep for the home tree Awaiting Input` chips sit under their
  replies.
- `chip-opened-thread.png` — tapping the `Regression sweep for the home tree`
  chip opens its child chat (`chat-atlas-sweep`).
- `switched-chat-no-stale-chip.png` — switching from Atlas to the Veil bot
  conversation shows no stale Atlas chips (Veil's ledger stays scoped to its
  own turns).

Reproduce:

```sh
adb shell am start -n sh.zeron.android/.MainActivity --ez demo true --es route chat:chat-atlas
adb exec-out screencap -p > after-chat-atlas.png
```

Checks run on the branch:

```sh
cargo test -p zeron-client --test demo bot_thread_chips_have_turns_in_the_demo_conversation
cd apps/android && ./gradlew :app:testDebugUnitTest :app:assembleDebug
```
