# ZelrahAC

ZelrahAC is an original, packet-first anticheat for Paper servers. It does not contain decompiled commercial code, copied messages, copied configuration layouts, obfuscation, hidden telemetry, remote commands, or license checks. False-positive resistance is treated as more important than aggressive punishment.

## Requirements

- Java 21 runtime and JDK
- Paper/Spigot-compatible server in the 1.8.8–1.21.x protocol family
- PacketEvents 2.13.0 installed as a server plugin

Legacy 1.8.8 server software must itself be capable of running on Java 21. ZelrahAC deliberately uses Java 21 bytecode; it cannot load in a Java 8 JVM.

## Build

The build is reproducible without Maven access because the exact compile/runtime artifacts are pinned in `libs/`.

```bash
./gradlew clean build
```

The deployable jar is written to `build/libs/ZelrahAC-1.1.1.jar`. Do not copy the `-sources` or `-javadoc` jar to the server.

## Installation

1. Stop the server.
2. Install PacketEvents 2.13.0.
3. Copy `ZelrahAC-1.0.0.jar` to `plugins/`.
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

## Checks

Movement: Speed A/B, Fly A/B, AirJump, NoFall, Jesus, Step, Spider, Phase, Glide, FastClimb, Strafe, InvalidMove, GroundSpoof, VehicleMove, and Elytra.

Combat: KillAura, AimAssist, Aimbot, Reach, HitBox, Criticals, AutoClicker A/B, MultiAura, NoSwing, KeepSprint, Velocity, AntiKnockback, and FastBow.

Player: BadPackets, Timer, Blink, PingSpoof, InventoryMove, FastUse, FastPlace, FastBreak, Scaffold, Tower, NoSlow, Regen, and ImpossibleActions.

Every subtype is a separate class and owns its own buffer and violation level. Shared processor output is reused instead of recomputing motion, rotation, click statistics, or latency for every check.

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
- `/zelrahac tempban <player> <duration> <reason>`
- `/zelrahac tempmute <player> <duration> <reason>`
- `/zelrahac unban|unmute|history <player>`

`replay` consumes the recorded packet timeline at its original cadence and shows the reviewing staff member the reconstructed movement stream. It does not create a server-side fake player entity.

## Permissions

- `zelrahac.admin`
- `zelrahac.alerts`
- `zelrahac.verbose`
- `zelrahac.inspect`
- `zelrahac.bypass`
- `zelrahac.bypass.<check>`
- `zelrahac.bypass.<check>.<type>`

Examples: `zelrahac.bypass.speed` and `zelrahac.bypass.speed.a`.

## Configuration

- `config.yml`: operating mode, database, webhook, Bedrock prefix
- `checks.yml`: enabled, punishable, setback, threshold, maximum buffer, decay, minimum TPS, maximum ping
- `punishments.yml`: separate movement/combat/player setback, kick, and command stages
- `messages.yml`: MiniMessage and legacy `&`/section colors
- `exemptions.yml`: join, teleport, world-change, packet-loss, and Bedrock safety policy

Invalid numeric values are rejected and replaced with safe defaults. `/zelrahac reload` updates live check objects without recreating sessions, clearing buffers, or losing the current evidence history.

## Capacity and backpressure

- There is no scheduler per player and the firewall has no packet queue.
- Firewall buckets and gameplay windows use fixed-size primitive arrays.
- Check profiling samples one in every 32 packet sequences instead of timing every check invocation.
- Latency snapshots are cached rather than allocated by every check.
- The JDBC writer queue is bounded to 4,096 records and webhook concurrency is bounded to 64 requests.
- World sampling is automatically staggered while TPS is already low; incompatible checks remain exempt during recovery.
- The 200-player synthetic load test includes the firewall, processors, gameplay analysis, all checks and bounded histories.

ZelrahAC does not require the entire machine heap. On a 14 GB host, leave memory for the operating system,
network buffers and native JVM memory instead of assigning all 14 GB to `-Xmx`. The appropriate heap still depends
on view distance, world generation and the rest of the plugin set; validate it with `/zelrahac performance` and a
Paper profiler under real traffic.

## Storage and privacy

SQLite is the default. MySQL can be selected in `config.yml`. Violation writes are serialized through one daemon worker and flushed during shutdown. ZelrahAC sends no data unless an administrator explicitly configures a webhook URL. There is no telemetry.

Temporary bans and mutes are UUID-based and stored in the `zelrah_punishments` table in the same configured
SQLite/MySQL database. Active entries are cached in memory, so login and chat checks do not query JDBC on the hot
path. `/zelrahac punish` cannot execute while the anticheat is in `SHADOW` or `LEARNING` mode.

Database retention is bounded by both age and row count. Defaults retain violations for 30 days and inactive
moderation history for 180 days, with hard caps of 250,000 and 50,000 rows. Cleanup runs asynchronously every six
hours in small batches, expires stale punishments, checkpoints SQLite WAL, and never deletes active punishments.
Use `/zelrahac dbstats` for row/size information and `/zelrahac dbcleanup` for an immediate asynchronous pass.

## Website and RCON bridge

`web-bridge/` contains a dependency-free Node.js backend for site integration. The browser must never receive the
RCON password or bridge API key. Keep Minecraft RCON firewalled, run the bridge on loopback or a private network,
and let the authenticated website backend proxy only the allowlisted endpoints. Setup and endpoint documentation
is in [`web-bridge/README.md`](web-bridge/README.md).

## Tests

`./gradlew test` covers prediction, ray/AABB intersection, buffer decay, ordering, high-ping and low-TPS exemptions, teleport/world changes, velocity, legitimate potion/slime/ice/elytra movement, click distributions, replay timing, concurrent delivery, cleanup, and a 200-player synthetic pipeline load.

## Developer API

See [`docs/API.md`](docs/API.md). The architectural boundaries and threading contract are documented in [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md).

## License

ZelrahAC is proprietary commercial software. Source access does not grant permission to use, copy, redistribute,
resell, sublicense, or publish it. Commercial deployment requires a separate written agreement from zelrah.dev;
see [`LICENSE`](LICENSE). Third-party dependencies retain their own licenses. PacketEvents is a required external
plugin and is not shaded into the ZelrahAC jar.
