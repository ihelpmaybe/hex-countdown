# How to use Hex Countdown

Unofficial tool. **Not financial advice.** No seed phrases. No wallet signing.

Shows days left until a HEX stake **ends** (when you can start ending / unstake flow), plus the **14-day grace** window after that.

The phone owns the data. Wear OS shows the same “next stake” countdown after sync.

## Android phone

1. Install `hex-countdown.apk` from [Releases](https://github.com/ihelpmaybe/hex-countdown/releases/latest) (or build from source).
2. Open the app → paste a **public wallet address** **or** import a HEX Watch maturity `.ics`.
3. Tap **Save** / **Refresh**. Stakes are stored on the phone (no seed phrase).
4. Add the **Hex Countdown** home-screen widget.
5. Optional: tap **Sync to watch** when Wear Hex Countdown is installed and paired.
6. Optional: paste a **Custom RPC** URL for PulseChain and/or Ethereum at the bottom of the phone app (empty = public failover). Never put a personal node into the published repo files.

## Wear OS / Galaxy Watch

1. Build/install the Wear APK (`-Target wear`, or `scripts/install-wear.ps1`).
2. Open **Hex Countdown** on the watch — it requests the phone snapshot (or use **Sync to watch** on the phone).
3. You’ll see days **until end**, or **grace left**, matching the phone tile.

## iPhone

Build from [`apple/`](./apple/). Mac + Xcode required. (Watch face for Hex Countdown on Apple Watch is not shipped yet — phone widget only on Apple.)

## Privacy & safety

- Read-only chain data via public or custom RPC.
- No custody. No connect wallet. No seed phrases.

## Build from source

See the root [README](./README.md) (Android) and [apple/README.md](./apple/README.md) (Apple).
