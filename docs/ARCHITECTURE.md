# Architecture

## Technical decisions

ZelrahAC uses PacketEvents only as a version adapter. Before normalization, `PacketFirewall` applies per-player
token buckets and payload/structure bounds. Dropped exploit traffic never reaches wrapper-heavy processing or the
check loop. The detection core accepts `PacketFrame`, `MovementData`, `ActionData`, and small value objects that
have no Bukkit dependency. This keeps 1.8.8–1.21.x protocol differences outside checks and makes packet recordings deterministic in tests.

One `PlayerSession` owns all mutable player state. Its `process` method is synchronized and rejects duplicate or decreasing sequence numbers. There is no player-specific scheduler. Four global main-thread tasks handle TPS observation, world sampling, latency probes, and replay playback.

Processors run before checks in a fixed order:

1. Movement and prediction
2. Rotation, GCD, sensitivity, acceleration, variance, and cinematic classification
3. Combat click intervals and distribution moments
4. Action state
5. Latency/timer balance
6. Server velocity response
7. Independent checks

`GameplayProcessor` maintains a fixed ten-second primitive bucket window after shared processing. It describes
activity for staff inspection but is intentionally excluded from punishment decisions.

Checks receive processed snapshots through `CheckContext`. They never query the world, Bukkit entities, or PacketEvents wrappers.

## Threading contract

- Packet receive/send: normalized and processed on the PacketEvents callback thread; session ordering is synchronized.
- Bukkit world/entity reads: main thread only, in `WorldSampler` and Bukkit listeners.
- Alerts, kicks, setbacks, and console commands: main thread only.
- JDBC writes: single async writer; shutdown waits for the queue to flush.
- Moderation login/chat decisions: lock-free in-memory lookup; punishment audit writes use a separate bounded JDBC worker.
- JDBC reads requested by a command: async, with output returned to the main thread.
- Webhooks: JDK asynchronous HTTP client.
- Website control: a separate allowlisted backend translates authenticated HTTPS requests into RCON commands; no arbitrary console endpoint exists.
- Database lifecycle: age retention and hard row ceilings are enforced in bounded asynchronous batches; active punishments are excluded from deletion.

## Load shedding and bounded resources

Firewall token buckets contain no packet queues. Per-player histories, rotation/click samples, latency samples,
transaction state and gameplay buckets all have fixed upper bounds. Database work uses a bounded 4,096-entry
queue and webhook delivery permits at most 64 concurrent requests. Check timings are sampled at 1/32 packet
sequences. When TPS falls below the configured safe range, checks exempt the affected data and the main-thread
world sampler spreads reads across two or four ticks until the server recovers.

## False-positive policy

No check punishes one ordinary suspicious packet. Each subtype has its own maximum buffer, threshold, decay, VL, and confidence. Join, teleport, world change, TPS, ping, loss, Bedrock, flight, vehicle, velocity, explosion, piston, web, liquids, climbables, ice, slime, honey, elytra, and riptide state are either global exemptions or explicit check inputs.

`CorrelationEngine` gives a risk bonus only when distinct signals occur in a five-second window. Risk decays over time. Punishment requires `ACTIVE` mode, `punishable: true`, the check threshold, category plan thresholds, and duplicate-event cooldown clearance.

Crossing a buffer threshold does not emit a violation for every following packet. Each check has a one-second
violation emission interval and consumes part of its buffer after publication. `GroundSpoof` requires eight fresh,
consecutive collision mismatches before it can add evidence. `FastBow` evaluates only a server-confirmed bow
projectile and compares its force with packet-observed charge time; generic use/release actions are ignored.

## History and evidence

The session ring stores up to 1,600 normalized frames without per-insert collection allocation. A flag captures the last 30 seconds into an immutable `EvidenceSnapshot`. Historical positions are separately indexed by entity ID for latency-compensated combat ray tracing.

## Compatibility boundary

Direct references are limited to Bukkit methods present across the supported API family. Newer movement state methods are resolved once to method handles by `CompatibilityAccess`. Floodgate detection is also resolved once and never reflected in the packet hot path. No chunk is loaded by ZelrahAC; unloaded chunks produce an exemption snapshot.
