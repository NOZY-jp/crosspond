---
tags: [project/crosspond]
---

# Android parity with iOS

[Track progress in the fork](https://github.com/NOZY-jp/crosspond/issues/1). Match behavior, not SwiftUI controls. At `5cdbfeec8`, Android has 23,085 lines of production Kotlin and zero `TODO`/`FIXME` markers. Home, chat, transcript and composer already cover the main iOS flows through the shared [`crates/mobile`](../crates/mobile) FFI. Compose handles native interactions; Rust owns transcript layout and shared behavior. The counts describe the source, not test coverage.

## Remaining gaps

Work from P0 down. Each row describes an independently verifiable change.

| Priority | Android change | Acceptance check |
| --- | --- | --- |
| P0 | Enable FCM push in release CI | Write Firebase client JSON from a CI secret to a temporary file and pass its **path** as `ZERON_GOOGLE_SERVICES_JSON`. Never log the contents. Verify notification delivery and tap-to-chat on a device; builds without configuration must still work with push dormant. |
| P1 | Reply to a message | Use `replyTarget` for a cancellable quote preview and send `replyTo` on a fresh run. Busy caveat (`#597`): Queue and Steer refuse replies. Keep the draft and quote, explain the refusal and allow retry when idle. |
| P1 | Suggest bots and warn about mentions in the composer | Use `mentionBots` and `botMentions` for `@bot` completion and warnings. Compare valid and unresolved names with iOS; editing away the mention must clear its warning. |
| P2 | Add Home Activity mode | Switch between the normal list and Activity. Compare ordering and updates against iOS for the same sessions; switching back must preserve selection. |
| P2 | Add Sleep, Wake and Stop Waiting to Home | Call `sleepSession` with a deadline or null to wake, and `stopWaiting` only when applicable. Verify the updated status after refresh and show failures without losing the session. |
| P2 | Pin and move sessions at a chosen position | Use `pinSessionAt` and `placeSession` for explicit placement. Move a session to the first and middle positions and verify order after reconnect. |
| P2 | Open bot threads from transcript chips | Feed `setBotThreads` with current thread data. Verify each chip opens the right conversation and stale chips disappear when switching chats. |
| P2 | Discover Direct hosts on the tailnet | Use `discoverHostsCore` to populate selectable hosts. Verify connection to a discovered host and retain manual entry when discovery fails or finds nothing. |
| P3 | Expose math rendering settings | Wire `setMath` and `mathFontData`. Check inline and block math, readable fallback when disabled, and preference persistence after restart. |
| P3 | Preserve state across foldable posture changes | Keep content and controls clear of a separating hinge. Fold and unfold mid-draft and verify the selected chat, draft and transcript anchor survive. |
| P3 | Extend instrumented UI coverage beyond launch | Add repeatable device or emulator tests for Home to chat, composing and replying, and state restoration. Document the test command and fixture setup; verify a broken interaction fails the test. |

## Catch up after each iOS PR

- [ ] Record the PR or commit and the observable change, including failure states. Check `apps/ios` and `crates/mobile` against the same Android flow.
- [ ] If already shared or iOS-only, record why no port is needed. Otherwise search the fork tracker and update or open one issue for the missing behavior.
- [ ] Reuse the core API, regenerate bindings if it changed, and adapt only the Android UI or platform integration. Avoid duplicating Rust logic.
- [ ] Run the relevant [Android tests](../apps/android/README.md#tests) and replay the iOS scenario on Android. Link the change, device and results in the issue before closing it.
