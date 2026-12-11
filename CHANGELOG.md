# Changelog

Notable user-facing changes in each release. The full commit history is
on GitHub; CI turns the matching section here into the release notes
when a version is tagged.

## 1.0.6

### Fixed
- Newly created Aether profiles connect now. The aether 2.4 core only serves its listener after it has registered a WARP account, scanned for a gateway (its own scan budgets run from 30 s up to 250 s for the thorough mode) and proven the tunnel end to end — while the app used to give the listener 30 seconds and then kill the core. A fresh profile could never make that window (a fresh start measured 40 s even on an unfiltered data-center network, and minutes on a filtered one), so every config created from scratch failed to connect, while profiles that had connected before reconnected in seconds from their saved gateway. The session now waits up to 5 minutes, and still ends the wait the moment the listener answers or the core gives up on its own
- Key renewal and the export registrations wait up to 5 minutes as well, so a slow WARP registration on a filtered network no longer cuts them off at two
- The SNI test waits as long as the tunnel's end-to-end validation can take (60 s over IPv4, 30 s over IPv6) instead of 25/15 s, so a gateway that merely answers slowly is not reported broken
- When an Aether session does fail, the message now says what actually happened — a core that ended on its own, one that was still finding its way through after 5 minutes (with a hint to try another scan mode or protocol), or a missing core — instead of the same "did not start" for all of them

## 1.0.5

### Fixed
- The app no longer crashes on launch: the 1.0.4 redesign drew the connect button's idle edge with a one-color linear gradient, and Compose's gradient shaders throw `IllegalArgumentException` when the color list has fewer than two entries and no stops — it fired on the very first frame the main screen painted, so the app closed the moment it opened. The idle edge is now a plain color stroke; the active states keep their gradient

## 1.0.4

### Changed
- A full visual rebrand — "Aurora": every screen now runs on deep ink surfaces with a violet-to-magenta aurora wash behind them (a violet glow pooling at the top of the main screen, a magenta one at the bottom), replacing the sky-blue glass look. Light mode moves to a porcelain-lavender palette
- New AminVPN identity: the top bar reads "Amin VPN" with a shield-and-bolt mark drawn in the aurora gradient, the connect button is a rounded slab with a gradient state stroke and a breathing glow (green when connected, amber while connecting), and every chip, rail, card and glow is retinted to the new palette
- New launcher icon, TV banner and side-menu logo in the same shield-and-bolt design: an adaptive icon on a real gradient background (with a monochrome layer for Android 13 themed icons) plus regenerated legacy bitmaps for every density

### Fixed
- The Quick Settings tiles are labelled "AminVPN: Connect / Disconnect" and "AminVPN: Update & Connect" instead of the old name

## 1.0.3

### Fixed
- The v2ray export connects now: the exported config dials the WARP gateway by its address, not its hostname — Xray resolves a hostname endpoint through its DNS app, and when that DNS is routed through the tunnel itself the two dead-lock and the config connects to nothing. The gateway is resolved at export time (and the last-known-gateway fallback is an address too), so the buyer's client has no DNS to deadlock on
- The Xray config no longer needs a geoip.dat for its private-range rule: the private CIDRs are written out

### Changed
- "Share for v2ray" puts the `wireguard://` link on the clipboard — v2rayNG and v2rayN take it with "add from clipboard" as a normal server — and shares the full Xray JSON config as a file; both come from the same WARP registration with the same IP settings

## 1.0.2

### New
- The share menu on an Aether profile now has two separate exports: "Share for v2ray (Xray config)" writes the full Xray-core JSON config — the wireguard outbound carries the very same IP settings the Aether tunnel runs with (private key, tunnel addresses, reserved bytes, endpoint, MTU 1280), with the SOCKS/HTTP inbounds v2rayN and v2rayNG dial by default — and "Share as WireGuard (.conf file)" writes the official two-block WireGuard conf the WireGuard app imports. Both land on the clipboard and in the share sheet as a ready-to-send file
- Both exports register a first WARP key when none is held, without touching the running session

## 1.0.1

### New
- Aether profiles can now be shared for v2ray: the profile menu gains "Share for v2ray (WireGuard)", which copies a standard `wireguard://` link that v2rayN, v2rayNG, Hiddify and NekoBox import with "add from clipboard". The link carries the WARP registration the core holds — private key, peer key, reserved bytes, tunnel addresses, and the endpoint the core last reached, with MTU 1280
- If the app holds no WARP key yet, the first share registers one in the background; the running session and every other profile are untouched, and keys already exported keep working at Cloudflare
- The export is limited to what a plain WireGuard client can carry: WARP alone, without the MASQUE transport or a Psiphon/Tor hop. Those two remain AminVPN-only

## 1.0.0

### New
- AminVPN, built from ArasClient: rebranded as its own app with its own package id (`com.aminvpn.client`), so it installs beside any other VPN client

### Fixed
- Adding or editing a config that is not the connected one no longer disconnects the running session
- Switching profiles is now an in-place core reload: the VPN interface, the foreground service and the notification all stay up, and the tunnel no longer tears down between configs
- Aether-based profiles (Aether WARP, Psiphon, Tor) always carry every app: the per-app proxy list is ignored while they run, in both VPN and root mode

## 1.9.1

### New
- Android TV support: the layout is scrolled back to a readable 960dp frame with overscan-safe margins, every control the D-pad can reach draws a focus ring, and each config carries a ⋮ button that opens share, edit and delete (the inline icons cannot be reached with a remote)

### Fixed
- 32-bit Android could not load the tunnel library: the daemon died with `dlopen failed: unknown reloc type 17`, the VPN key icon dropped, and the connect button spun forever. The library is rebuilt with emulated TLS, and a test plus a CI audit now reject a rebuild that brings the relocation back
- A core or tunnel that fails to start now reports the reason and clears the spinner instead of leaving a session that never connects; a core process that dies mid-connect is detected within seconds
- A failed or cancelled start no longer leaves the VPN interface or its key icon behind

### Under the hood
- Updated the xray core to patterniha v26.12.1: TLS record handling fix, HTTPUpgrade data-loss fix, uTLS fingerprint selection, and a batch of upstream security and stability fixes
- Geo data now comes from the maintained FDeghy/Iran-v2ray-rules fork (Chocolate4U is inactive)
- Fixed MASQUE server-side forwarding so client TCP/UDP flows reach the dispatcher

## 1.9.0

### New
- Four app themes, picked during onboarding and switchable in Settings
- First-run coach-mark guide that spotlights the real controls instead of text pages
- Jalali (Persian) dates for subscription expiry

### Improved
- Subscription tab rail and two-column config cards rebuilt in the PattNG style
- Ping results are color-coded by delay; tap the stop icon to cancel a running test
- Bottom bar text shrinks to fit instead of truncating
- Unified corner radius across cards and bars; cleaner menus and insets
- Inter + Dastkhat typography

### Under the hood
- New xray core (patterniha v26.11.21) with Serverless-for-Iran v62 support
- Rebuilt native libraries: libaether 2.4.0 and the hev socks tunnel 2.20.0, with the JNI package-name fix and a hardened tun2socks start that can no longer kill the VPN process
- The whole release is now compiled and signed by GitHub Actions from pinned sources

## 1.8.97

### New
- Real disconnected ping: socket RTT to the server, not a guess
- IKEv2 CA certificate support and ikev2:// subscription import fixes

### Fixed
- Announcement banner hidden when a subscription carried both volume and time
- Announcement toggle showing the same state on and off
- "Used · Unlimited" display for subscriptions with total=0
