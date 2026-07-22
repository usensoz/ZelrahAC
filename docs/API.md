# Developer API

Acquire the API only after ZelrahAC has enabled:

```java
ZelrahACApi api = ZelrahACProvider.get();
```

## Read a session

```java
PlayerSession session = api.session(player.getUniqueId());
if (session != null) {
    double risk = session.risk().current();
    GameplaySnapshot gameplay = session.gameplay().current(System.nanoTime());
    LatencySnapshot network = session.latency().current();
    PacketFirewallSnapshot firewall = session.firewall().snapshot(System.nanoTime());
}
```

Session processor values are safe to read as snapshots. External plugins must not call `PlayerSession.process`; packet ownership belongs to ZelrahAC.
Gameplay classification is descriptive staff context and must not be treated as a violation by integrations.

## Temporary exemption

```java
api.exempt(player.getUniqueId(), Duration.ofSeconds(10));
```

## Custom exemption

```java
api.registerExemption("my-plugin:minigame", (session, check) ->
    myGameManager.isInSetupPhase(session.playerId())
);

// During your plugin shutdown:
api.unregisterExemption("my-plugin:minigame");
```

Predicates execute in the packet path. They must be fast, thread-safe, allocation-conscious, and must not call Bukkit/Paper APIs.

## Violation listener

```java
ViolationListener listener = violation -> {
    // Do not call Bukkit API here; marshal Bukkit work to the main thread.
    auditQueue.offer(violation);
};

api.registerViolationListener(listener);
api.unregisterViolationListener(listener);
```

`Violation` exposes the player, check metadata, independent VL/buffer, confidence from 0–100, correlated risk from 0–100, evidence text, and timestamp.

## CombatLogX status

```java
CombatTagStatus status = api.combatStatus(player.getUniqueId());
if (status.available() && status.tagged()) {
    long taggedMillis = status.taggedMillis();
}
```

`available()` is false when CombatLogX is missing, disabled, incompatible, or disabled in ZelrahAC's configuration.
The method is intended for main-thread plugin integrations because resolving an online Bukkit player and querying
CombatLogX belong to the platform boundary; it must not be called from packet callbacks.

## Stability

The public entry points are `ZelrahACApi`, `ZelrahACProvider`, immutable value records (including
`CombatTagStatus`), `ViolationListener`, and the custom exemption predicate. Processor implementation classes are
visible for inspection and testing but are not promised as a binary-stable integration surface.
