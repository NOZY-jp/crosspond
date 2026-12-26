# Android Host Book tailnet discovery screenshots (issue #9)

Captured on the API 34 emulator (`miroyaApi34`, x86_64, 1080×2400 at 420 dpi,
light theme) with the debug APK built from this branch.

Before: [`../qr-pairing/after-hosts.png`](../qr-pairing/after-hosts.png) — the
Hosts page before automatic discovery (the same 1080×2400 at 420 dpi viewport,
committed with the QR pairing work). The new section sits between **Paired
hosts** and **Add a host**, and the existing Scan pairing code / Pair with a
string / Find a host entries stay below it.

The sweep states are driven with the debug-only launch extra
`--es host-discovery found|empty|error|loading|legacy` (see
[`../../README.md`](../../README.md)); on a real phone
`discoverHostsCore` returns no hosts because neither phone ships a Tailscale
CLI, which is the `empty` answer it already shows.

- `after-found.png`: two hosts discovered after the automatic sweep
  (`Studio` macOS, `Build box` linux), each a tappable row with its address,
  platform and "Not paired", plus "Scan your tailnet" to rerun the sweep.
- `after-loading.png`: the sweep is still running — "Scanning…" with the
  progress indicator, and "Looking for hosts…" with the peers queried line.
- `after-empty.png`: the sweep answered with no hosts — "No new hosts" and
  the note that phones have no Tailscale CLI and a string is the fallback.
- `after-error.png`: the sweep failed — "Couldn't sweep this tailnet" with the
  error text and "Tap to try again".
- `after-legacy-tap.png`: tapping an older host with no published pin shows
  the "Pair with its string" alert, the paste fallback iOS uses.
