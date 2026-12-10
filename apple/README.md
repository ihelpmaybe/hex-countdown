# Apple — Hex Countdown

SwiftUI + WidgetKit sources for **Hex Countdown** (iPhone + home widget).

**Source only.** You need a **Mac with Xcode** to compile, sign, and install.

Everyday steps: [../USAGE.md](../USAGE.md).

## Targets

| Target | What you get |
|--------|----------------|
| `HexCountdown` | iPhone app — stake maturity inputs |
| `HexCountdownWidget` | iPhone home-screen countdown widget |

App Group: `group.com.ihelpmaybe.pulsechainwidgets`.

## Generate Xcode project

```bash
cd apple
xcodegen generate
open HexCountdown.xcodeproj
```

Set your Development Team in Xcode, then build/run on device or simulator.
