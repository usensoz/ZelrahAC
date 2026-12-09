<p align="center">
  <img src="docs/zelrahac-banner.svg" alt="ZelrahAC — packet-first anti-cheat for Paper servers" width="100%">
</p>

<p align="center">
  <strong>Evidence-driven detection. Conservative enforcement. Built for server operators.</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-21-20262d?style=flat-square" alt="Java 21">
  <img src="https://img.shields.io/badge/Platform-Paper-20262d?style=flat-square" alt="Paper">
  <img src="https://img.shields.io/badge/PacketEvents-2.13.0-20262d?style=flat-square" alt="PacketEvents 2.13.0">
  <img src="https://img.shields.io/badge/License-Commercial-20262d?style=flat-square" alt="Commercial license">
</p>

<p align="center">
  <a href="#requirements">Requirements</a> · <a href="#installation">Installation</a> · <a href="#checks">Detection</a> · <a href="#commands">Commands</a> · <a href="#developer-api">Developer API</a>
</p>

ZelrahAC is an original, packet-first anticheat for Paper servers. It does not contain decompiled commercial code, copied messages, copied configuration layouts, obfuscation, hidden telemetry, remote commands, or license checks. False-positive resistance is treated as more important than aggressive punishment.

> **Commercial source-available software — not open source.** This public repository exists for transparency,
> security review, and pre-purchase evaluation. No public binary or deployment license is provided here. To obtain
> an authorized ZelrahAC download, a commercial server license, updates, or support, email
> **[zelrahcompany@gmail.com](mailto:zelrahcompany@gmail.com)**.

> **Ticari lisans ve indirme:** Bu deponun herkese açık olması kullanım izni vermez. Yetkili ZelrahAC `.jar`
> dosyasını, sunucu kullanım hakkını ve desteği edinmek için
> **[zelrahcompany@gmail.com](mailto:zelrahcompany@gmail.com)** adresine e-posta gönderin.

## At a glance

| Capability | Approach |
|:--|:--|
| Movement and combat | Packet-first checks with shared processors |
| Network resilience | Latency and server-tick-aware evidence |
| Moderation | Persistent punishments, staff alerts and replay |
| Privacy | Local storage; opt-in webhooks, no telemetry |
| Operating modes | Shadow, learning and active enforcement |

---

## Requirements

- Java 21 runtime and JDK
- Paper/Spigot-compatible server in the 1.8.8–1.21.x protocol family
- PacketEvents 2.13.0 installed as a server plugin
- Optional: a server-version-compatible CombatLogX V11 build for combat-tag integration

Legacy 1.8.8 server software must itself be capable of running on Java 21. ZelrahAC deliberately uses Java 21 bytecode; it cannot load in a Java 8 JVM.

## Build

The following maintainer build command is documented for authorized licensees and security review. Its presence
does not grant permission to build, install, or deploy ZelrahAC. The exact compile/runtime artifacts are pinned in
`libs/`, allowing authorized builds without Maven access.

```bash
./gradlew clean build
```

The deployable jar is written to `build/libs/ZelrahAC-1.8.0.jar`. Do not copy the `-sources` or `-javadoc` jar to the server.

## Installation

1. Stop the server.
2. Install PacketEvents 2.13.0.
3. Copy `ZelrahAC-1.8.0.jar` to `plugins/`.
4. Start the server once to generate configuration files.
5. Keep `mode: SHADOW` while thresholds are evaluated with real traffic.
6. Grant staff permissions and use `/zelrahac alerts`.

No ban command is executed in `SHADOW` or `LEARNING` mode. `LEARNING` records data without staff accusation alerts. `ACTIVE` executes only checks explicitly marked `punishable: true`.

## Detection pipeline

```text
PacketEvents adapter -> normalized PacketFrame -> per-player ordered session
-> shared movement/rotation/combat/velocity/collision/latency processors
-> independent checks -> buffer + decay + confidence
-> correlation + risk -> evidence -> alert/storage/webhook/punishment
```

The packet thread never calls the Bukkit world or command API. A single main-thread sampler publishes immutable environment snapshots. Database writes and webhook requests run asynchronously; punishment commands, kicks, teleports, and staff messages are marshalled to the main thread.

## Packet firewall and gameplay analysis

The packet firewall runs before wrapper allocation and check dispatch. Per-player token buckets cap global,
movement, combat, interaction, inventory, payload, chat, and other traffic independently. Structurally invalid
positions, rotations, actions, oversized plugin messages, books, signs, and command-completion requests are
dropped without turning network instability into a cheat violation. Limits are intentionally above legitimate
client traffic and can be changed under `firewall` in `config.yml`.

`/zelrahac profile <player>` includes a rolling ten-second gameplay summary. It reports PvP, building, mining,
exploration or idle activity together with movement/action rates, distance, jitter, packet loss, timer clock,
lag-burst state, and firewall counters. Gameplay style is staff context only and never constitutes guilt.

Timer analysis uses an 80-movement sliding clock, transaction freshness, rolling packet loss, RTT jitter and
server tick stalls. High ping above 250 ms, excessive jitter/loss, transaction backlog, low TPS, and packets
arriving in a catch-up burst after a network gap make Timer evidence unreliable and therefore suppress the check.

## Chat protection

Automatic chat protection has three independent decaying evidence channels: rapid-message flood, duplicate/similar
message spam, and word-boundary-aware prohibited language. Unicode, Turkish characters, common leetspeak,
punctuation splitting, repeated letters, and spelled-out terms are normalized within a hard 256-character analysis
limit. Short prohibited fragments do not match inside innocent words. One quick follow-up message is allowed by
default, and one suspicious message may be cancelled and warned but never automatically mutes by itself; the
configured buffer and minimum incident count must both be met.

The default automatic mute is 10 minutes and is stored in the same UUID-based `zelrah_punishments` table as manual
moderation. It expires without a restart. Staff alerts are rate-limited, muted-player notices are capped at one per
second, profiles are released on quit, and no scheduler or unbounded message history is created per player. Configure
all thresholds, the prohibited-word list, mute reason, staff alerts, and actions under `chat-protection` in
`config.yml`. Players with `zelrahac.chat.bypass` are excluded.

Bundled automatic ban, kick, ChatGuard mute, AntiCheat threshold, and CombatLogX audit reasons are Turkish. Exact
English stock values from older releases are localized in memory during upgrade; administrator-written reasons and
custom punishment commands are never translated or rewritten.

## Public moderation announcements

Every Zelrah-owned ban and mute is announced to online players only after the punishment has been persisted. The
default Turkish MiniMessage layout shows the player, reason, duration, source, and actor. Automatic AntiCheat and
ChatGuard actions are attributed as `ZelrahAC:AntiCheat` and `ZelrahAC:ChatGuard`; staff commands retain the staff
member's name. Historical punishments loaded during startup and kick audit rows are never announced.

Simultaneous attempts for the same player and punishment type are coalesced for five seconds using a fixed-size
deduplication ring, so correlated checks cannot flood chat. Ban announcements, mute announcements, source labels,
the permanent-duration label, cooldown, and the complete visual layout are configurable under
`moderation.announcements` in `config.yml` and the `moderation-announcement-*` keys in `messages.yml`.

## Periodic security broadcast

ZelrahAC can publish an infrequent Turkish status card after a random 20–35 minute delay. When retained moderation
history contains automatic AntiCheat bans, the card reports the number of distinct UUIDs banned by
`ZelrahAC:AntiCheat`; otherwise it uses a truthful protection-active message without inventing a statistic. It also
reminds players that cheating ends in removal and describes ZelrahAC's packet-based, latency-aware protection.

The main thread performs only a constant-time due check every 20 seconds. The indexed `COUNT(DISTINCT player_uuid)`
query runs asynchronously only when a card is due, and the rendered result returns to the main thread for broadcast.
There is no per-player scheduler. Configure the enable switch, random interval, and minimum online-player count under
`anticheat-broadcasts` in `config.yml`; edit both `anticheat-broadcast-*` templates in `messages.yml`. A reload safely
invalidates an in-flight result from the previous configuration.

## Checks

Movement: Speed A/B, Fly A/B, AirJump, NoFall, Jesus, Step, Spider, Phase, Glide, FastClimb, Strafe, InvalidMove, GroundSpoof, VehicleMove, and Elytra.

Combat: KillAura A/B, AimAssist A/B, Aimbot, Reach A/B, HitBox, Criticals, AutoClicker A/B/C, MultiAura, BackTrack, NoSwing, KeepSprint, Velocity, AntiKnockback, and FastBow.

Player: BadPackets, Timer, Blink, PingSpoof, InventoryMove, FastUse, FastPlace, FastBreak, Scaffold, Tower, NoSlow, Regen, and ImpossibleActions.

Every subtype is a separate class and owns its own buffer and violation level. Shared processor output is reused instead of recomputing motion, rotation, click statistics, or latency for every check.
The combat processor also exposes movement silence, accumulated rotation travel, target transitions, interval entropy,
and repeating click-pattern scores. Historical entity ray tracing is cached once per attack and rejected when the
nearest history sample is too stale. New PvP checks remain non-punishable by default and require sustained evidence.

## Commands

- `/zelrahac`
- `/zelrahac alerts`
- `/zelrahac verbose`
- `/zelrahac check <check> <on/off>`
- `/zelrahac profile <player>`
- `/zelrahac inspect <player>`
- `/zelrahac replay <player>`
- `/zelrahac violations <player>`
- `/zelrahac exempt <player> <duration>`
- `/zelrahac reload`
- `/zelrahac debug`
- `/zelrahac performance`
- `/zelrahac punish <player>`
- `/zelrahac ban <player> <reason>`
- `/zelrahac tempban <player> <duration> <reason>`
- `/zelrahac tempmute <player> <duration> <reason>`
- `/zelrahac kick <player> <reason>`
- `/zelrahac unban|unmute|history <player>`
- `/zelrahac combat <player>`
- `/mute <player> <duration> <reason>`
- `/unmute <player>`

If another plugin also registers `/mute`, ZelrahAC's guaranteed namespaced forms are `/zelrahac:mute` and
`/zelrahac:unmute`.

`replay` consumes the recorded packet timeline at its original cadence and shows the reviewing staff member the reconstructed movement stream. It does not create a server-side fake player entity.

## Permissions

- `zelrahac.admin`
- `zelrahac.alerts`
- `zelrahac.verbose`
- `zelrahac.inspect`
- `zelrahac.moderation`
- `zelrahac.ban`, `zelrahac.tempban`, `zelrahac.unban`
- `zelrahac.mute`, `zelrahac.tempmute`, `zelrahac.unmute`
- `zelrahac.chat.alerts`, `zelrahac.chat.bypass`
- `zelrahac.kick`, `zelrahac.history`
- `zelrahac.bypass`
- `zelrahac.bypass.<check>`
- `zelrahac.bypass.<check>.<type>`

Examples: `zelrahac.bypass.speed` and `zelrahac.bypass.speed.a`.

## Configuration

- `config.yml`: operating mode, database, webhook, Bedrock prefix, packet firewall, chat protection, moderation announcements, periodic AntiCheat broadcasts, CombatLogX bridge
- `checks.yml`: enabled, punishable, setback, threshold, maximum buffer, decay, minimum TPS, maximum ping
- `punishments.yml`: separate movement/combat/player setback, kick, and command stages
- `messages.yml`: MiniMessage and legacy `&`/section colors
- `exemptions.yml`: join, teleport, world-change, packet-loss, and Bedrock safety policy

Invalid numeric values are rejected and replaced with safe defaults. `/zelrahac reload` updates live check objects without recreating sessions, clearing buffers, or losing the current evidence history.
On upgrades, bundled check defaults are loaded first and the existing `checks.yml` is applied as an override. New
check types therefore start with their conservative release thresholds without overwriting administrator changes.

## Capacity and backpressure

- There is no scheduler per player and the firewall has no packet queue.
- Firewall buckets and gameplay windows use fixed-size primitive arrays.
- Check profiling samples one in every 32 packet sequences instead of timing every check invocation.
- Latency snapshots are cached rather than allocated by every check.
- The JDBC writer queue is bounded to 4,096 records and webhook concurrency is bounded to 64 requests.
- Periodic public security statistics use one indexed async count query at most once per configured 20–35 minute window.
- World sampling is automatically staggered while TPS is already low; incompatible checks remain exempt during recovery.
- The 200-player synthetic load test includes the firewall, processors, gameplay analysis, all checks and bounded histories.

ZelrahAC does not require the entire machine heap. On a 14 GB host, leave memory for the operating system,
network buffers and native JVM memory instead of assigning all 14 GB to `-Xmx`. The appropriate heap still depends
on view distance, world generation and the rest of the plugin set; validate it with `/zelrahac performance` and a
Paper profiler under real traffic.

## Storage and privacy

SQLite is the default. MySQL can be selected in `config.yml`. Violation writes are serialized through one daemon worker and flushed during shutdown. ZelrahAC sends no data unless an administrator explicitly configures a webhook URL. There is no telemetry.

Permanent bans, temporary bans, mutes, and kick audit rows are UUID-based and stored in ZelrahAC's own
`zelrah_punishments` table in the configured SQLite/MySQL database. Active entries are cached in memory, so login
and chat checks do not query JDBC on the hot path. One global asynchronous sweep expires due punishments every 20
seconds; login/chat lookups also reject an expired entry immediately. `/zelrahac punish` cannot execute while the
anticheat is in `SHADOW` or `LEARNING` mode.

Database retention is bounded by both age and row count. Defaults retain violations for 30 days and inactive
moderation history for 180 days, with hard caps of 250,000 and 50,000 rows. Cleanup runs asynchronously every six
hours in small batches, expires stale punishments, checkpoints SQLite WAL, and never deletes active punishments.
Use `/zelrahac dbstats` for row/size information and `/zelrahac dbcleanup` for an immediate asynchronous pass.

## CombatLogX compatibility

CombatLogX is a soft dependency: both plugins can run independently, and ZelrahAC never fails startup when it is
absent. When a compatible V11 API is detected, `/zelrahac combat` and `/zelrahac profile` expose live tag state and
elapsed tag time. ZelrahAC administrative bans/kicks untag the player first by default, preventing CombatLogX from
treating a forced staff removal as a voluntary combat logout. Genuine CombatLogX logout punishments can be written
to ZelrahAC's moderation history as `KICK` audit rows. These behaviours are independently configurable under
`integrations.combatlogx`; no CombatLogX files or settings are modified.

The exact stock punishment commands and kick reasons from older releases are migrated in memory to their Turkish
ZelrahAC defaults on upgrade. Customized values remain untouched, so servers intentionally using another punishment
plugin keep that integration.

## Website and RCON bridge

`web-bridge/` contains a dependency-free Node.js backend for site integration. The browser must never receive the
RCON password or bridge API key. Keep Minecraft RCON firewalled, run the bridge on loopback or a private network,
and let the authenticated website backend proxy only the allowlisted endpoints. Setup and endpoint documentation
is in [`web-bridge/README.md`](web-bridge/README.md).

## Tests

`./gradlew test` covers prediction, ray/AABB intersection, buffer decay, ordering, high-ping and low-TPS exemptions, teleport/world changes, velocity, legitimate potion/slime/ice/elytra movement, periodic and human click distributions, KillAura target switching, movement-suspension attacks, sustained reach, replay timing, concurrent delivery, permanent/temporary moderation persistence, replacement-safe expiry, public announcement source attribution/deduplication, periodic broadcast timing/stale-result safety/distinct-ban statistics, chat normalization/flood/spam/profanity/decay, cleanup, and a 200-player synthetic pipeline load.

## Developer API

See [`docs/API.md`](docs/API.md). The architectural boundaries and threading contract are documented in [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md).

## License

ZelrahAC is proprietary, source-available commercial software and is **not open source**. Public source access does
not grant permission to build, run, install, deploy, modify, redistribute, resell, sublicense, or publish the
software. The repository does not distribute an authorized production binary. Commercial licensing and authorized
downloads require a separate written agreement; contact
**[zelrahcompany@gmail.com](mailto:zelrahcompany@gmail.com)** and read [`LICENSE`](LICENSE). Third-party dependencies
retain their own licenses. PacketEvents is a required external plugin and is not shaded into the ZelrahAC jar.

## Support

If you find my work useful, you can support my independent software development on [Buy Me a Coffee](https://buymeacoffee.com/usensoz). Voluntary support does not grant any additional software license rights.
