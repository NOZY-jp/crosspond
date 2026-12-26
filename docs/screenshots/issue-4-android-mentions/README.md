# Android composer `@` bot mentions and warnings (issue #4)

Captures from the Android app (`sh.zeron.android`, debug build of this branch) on
the `miroyaApi34` AVD (Pixel 6 profile, Android 14 / API 34, 1080×2400, light
theme), offline demo workspace, route `chat:chat-veil`:

```sh
adb shell am start -n sh.zeron.android/.MainActivity \
  --ez demo true --es route chat:chat-veil
```

| Capture | What it shows |
| --- | --- |
| [before-files-only.png](before-files-only.png) | Pre-change baseline from the repository (`apps/android/screenshots/mention-suggestions.png`): file suggestions only, no bot rows, no warning state. |
| [bot-suggestions.png](bot-suggestions.png) | Typing `@`: `BOTS` rows with seeded wash avatars, `@handle` and `name · device` subtitles, then `FILES` rows — the same layout and six-row cap as iOS `MentionSuggestions`. |
| [bot-selected.png](bot-selected.png) | Picking Hermes inserts the textual `@hermes ` token, which is sent as text for `MentionBots` rather than encoded as a file link. |
| [mention-warning.png](mention-warning.png) | Finished token `@ghost `: clear warning above the composer with the engine's wording (`@ghost: no bot by that name`). |
| [mention-warning-cleared.png](mention-warning-cleared.png) | Deleting the mention clears the warning immediately (the strip is derived from the draft, not a stale toast). |
| [file-mentions-still-work.png](file-mentions-still-work.png) | Existing file mentions still work: `@lay` lists files, selecting `@mod.rs` inserts the file token and raises no bot warning; it encodes to a `zeron-file:` link on send. |

Warning wording matches `zeron_proto::bot_mention::Unresolved::describe` /
iOS `CoreSessionSource.deliverMentions`; on send the app calls
`botMentions(text)` then `mentionBots(text)` and reports the first unresolved
handle via the app snackbar in the host's own words.
