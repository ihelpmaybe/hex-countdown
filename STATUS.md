# Status — Hex Countdown

## Mode

`maintain` — stake maturity + 14-day grace (phone widget + Wear OS).

## Contract

- Paste wallet → HEX stakeLists (PulseChain + Ethereum)
- Or import HEX Watch maturity `.ics`
- Phone owns snapshot; Wear sync via MessageClient (+ connected-node fallback)
- Custom RPC optional (in-app); shipped `rpc.json` empty
- No background RPC; widget paints cache; alarm for next end/grace day

## Verified

- 2026-12-10 — Phone + Wear APKs; Wear face days-until-end; public repo + release APKs
- 2026-12-10 — Custom RPC prefs + Wear capability advertise / node fallback

## Next

maintain
