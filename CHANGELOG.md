# Changelog

## Documentation - 2026-07-23

- Published clear source-available commercial terms for the public repository; public visibility does not grant a
  server deployment, modification, redistribution, or production-use license.
- Added the official `zelrahcompany@gmail.com` contact for authorized compiled downloads, commercial licenses,
  deployment rights, updates, and support.

## 1.8.0 - 2026-07-23

- Added configurable Turkish ZelrahAC security cards at a random 20–35 minute interval with a minimum-online-player
  gate, truthful zero-history fallback, deterrence wording, and packet/latency-aware product messaging.
- Added an indexed asynchronous distinct-UUID count for bans attributed specifically to `ZelrahAC:AntiCheat`;
  staff bans, duplicate rows for one UUID, mutes, and kick audits cannot inflate the displayed statistic.
- Kept the packet and tick hot paths isolated: one global constant-time due check runs every 20 seconds and the DB
  query occurs only when a broadcast is due. Reload tokens suppress stale async results.
- Added timing, empty-history, reload-race, actor-filter, and distinct-count regression coverage; the suite now
  contains 84 passing tests.

## 1.7.1 - 2026-07-23

- Localized every Zelrah-generated punishment reason: movement, PvP, invalid-client, ChatGuard mute, AntiCheat
  threshold kick, CombatLogX logout audit, and the missing-reason fallback are now Turkish.
- ChatGuard substitutes Turkish violation labels for `%type%`, while reasons manually entered by staff remain
  byte-for-byte unchanged.
- Added safe in-memory migration for the exact English stock ban commands, kick messages, and automatic mute reason;
  administrator-customized values are preserved.
- Added regression coverage for Turkish fallbacks and upgrade migration; the suite now contains 80 passing tests.

## 1.7.0 - 2026-07-22

- Added stylish, server-wide, fully configurable MiniMessage announcements for every Zelrah-owned ban and mute.
- Announcements include player, reason, duration, actor, and an automatic/manual source label and run on the main
  thread even when ChatGuard applies a mute from async chat processing.
- Added accurate `ZelrahAC:AntiCheat` and `ZelrahAC:ChatGuard` attribution while preserving staff names for manual
  commands and forced punishments.
- Added a fixed-size five-second deduplication ring so simultaneous correlated checks cannot flood public chat;
  startup-loaded punishments and kick audit rows are intentionally silent.
- Hardened message replacement so player names and reasons cannot recursively inject another configured placeholder.
- Expanded moderation listener, actor scoping, failure isolation, template selection, filtering, and deduplication
  coverage; the suite now contains 76 passing tests.

## 1.6.0 - 2026-07-22

- Added independent anti-flood, duplicate/similar-message anti-spam, and Turkish/Unicode/leet-aware prohibited
  language analysis with separate buffers, decay, minimum incident counts, and configurable thresholds.
- Added conservative automatic chat mutes backed by ZelrahAC's UUID moderation database; one suspicious message can
  be filtered but cannot trigger an automatic mute, and one rapid follow-up message is tolerated by default.
- Added bounded four-message similarity history, fixed-size flood timing storage, 256-character analysis limits,
  warning/staff-alert rate limits, quit cleanup, and chat risk details in `/zelrahac profile`.
- Added global `/mute <player> <duration> <reason>` and `/unmute <player>` commands with namespaced fallbacks,
  granular permissions, live notification, tab completion, configurable messages, and automatic expiry.
- Added chat normalization, false-positive, independent-signal correlation, evidence accumulation, decay, and
  lifecycle tests; the suite now contains 68 passing tests.

## 1.5.0 - 2026-07-22

- Added ZelrahAC-owned permanent bans alongside UUID-based temporary bans and mutes.
- Added `/zelrahac ban`, `/zelrahac kick`, granular moderation permissions, configurable disconnect screens,
  and inactive kick audit rows in `zelrah_punishments`.
- Added a single global 20-second expiry sweep; due punishments also expire lazily on access and cannot revoke a
  newer replacement punishment.
- Corrected moderation retention so revoked permanent records age out by creation time while active bans are never
  deleted.
- Added an optional CombatLogX V11 bridge with live tag status, profile/RCON visibility, tag duration tracking,
  administrative untag-before-kick/ban, and CombatLogX punishment audit history.
- Switched the default ACTIVE-mode command ladders to ZelrahAC's own ban command and migrates the exact 1.4
  bundled command values in memory without rewriting customized punishment commands.
- Added SQLite persistence and expiry-race tests; the suite now contains 57 passing tests.

## 1.4.0 - 2026-07-22

- Added `KillAura B` for rotation-deficient player target switches.
- Added `AimAssist B` for sustained target-center locking with human-variance safeguards.
- Added `Reach B` for repeated low-excess historical reach instead of single-hit punishment.
- Added `AutoClicker C` using interval entropy and repeating multi-interval patterns.
- Added `BackTrack A` for attacks during movement-packet suspension with transaction, ping,
  jitter, packet-loss, lag-burst, and TPS reliability gates.
- Cached latency-compensated ray tracing once per attack across combat checks.
- Added combat snapshot telemetry for rotation travel, movement silence, target changes,
  click entropy, and click periodicity using fixed-size primitive storage.
- Added low-allocation stationary position heartbeats so stale history is rejected safely.
- Kept all new checks non-punishable by default and added conservative per-check settings.
- Added safe check-configuration migration: bundled defaults are merged before existing administrator overrides.
- Expanded the suite to 52 passing tests, including legitimate PvP and high-ping controls.
