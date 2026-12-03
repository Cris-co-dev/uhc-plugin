# RF-04b — STARTING, freeze and start countdown

Objective: add a `STARTING` phase where teleported players are frozen until a configurable countdown ends, then unfreeze them and let grace/border start at 0:00.
Branch: `dev-1`. Delivery: single feature branch, work-unit commits. Test runner: `mvn -q test`.

## Specs

- **S1** New `GameState.STARTING` between `WAITING` and `GRACE`: `WAITING → STARTING → GRACE → PVP → SHRINKING → ENDED`. `isActive()` is true for `STARTING`, `GRACE`, `PVP`, `SHRINKING`.
- **S2** `GameManager.start()` moves `WAITING`/`ENDED → STARTING` and does **not** start the clock. Entering `GRACE` (via `advance`/`transitionTo`) starts the central clock at 0. `stop()` during `STARTING` returns to `WAITING`; `stop()` during other active states returns `ENDED`.
- **S3** On a successful teleport the player is frozen: `setGravity(false)`, `setInvulnerable(true)`, `setFallDistance(0)`, velocity zeroed. Original gravity and invulnerable flag are stored and restored on unfreeze.
- **S4** Frozen players cannot move (yaw/pitch rotation allowed), cannot break, place or interact (blocks and entities), and take no damage.
- **S5** When all teleports finish, a configurable countdown starts (default 10 s). A title shows the remaining seconds each second; a sound plays in the last 5 seconds. At 0 the players are unfrozen and the state moves to `GRACE`, so grace and border start at 0:00.
- **S6** A player who disconnects or whose teleport fails/times out (default 30 s) is removed from the wait and does not block the start.
- **S7** `/uhc stop` during `STARTING` cancels the countdown, unfreezes everyone and returns to `WAITING`. `/uhc start` is rejected while `STARTING`.
- **S8** Config `start.countdown-seconds` (default 10) and `start.teleport-timeout-seconds` (default 30), validated positive.
- **S9** While a player is frozen for the start, they receive Regeneration so they are topped off before the match; the effect is removed on unfreeze. Its duration covers the teleport wait plus the countdown.

## Tasks

- T1 (S1,S2) Add `STARTING` to `GameState`; rework `GameManager`; update `GameManagerTest`, `MatchClockTest`. — done (`GameState`, `GameManager`, tests green).
- T2 (S8) Add `StartConfig` + `config.yml` keys + `StartConfigTest`. — done (defaults 10/30, rejects non-positive and non-integer).
- T3 (S3,S4) Add `PlayerFreezer` + `FrozenPlayerListener` + tests. — done (`PlayerFreezerTest`, `FrozenPlayerListenerTest`).
- T4 (S3,S5,S6) Add `CountdownDisplay`, `StartCountdown`, `BukkitCountdownDisplay` + tests. — done (`StartCountdownTest`).
- T5 (S5,S6,S7) Add `MatchStarter`/`DefaultMatchStarter`/`StartEvent` + tests; extend `PlayerSpawner`/`MatchSpawner` with freeze hook and teleport timeout. — done (`DefaultMatchStarterTest`).
- T6 (S5,S7) Update `UhcCommand` + `UhcCommandTest`; wire everything in `UhcMain`. — done.
- T7 (S9) Apply Regeneration on freeze and remove it on unfreeze via `PlayerFreezer` lifecycle hooks; wired in `UhcMain`. — done.

## Log

- **L1** (user request, verbatim): "Un requerimiento de ultimo momento: RF-04b. Congelamiento y cuenta regresiva de inicio Nuevo estado STARTING (WAITING → STARTING → GRACE → ...). Cada jugador queda congelado al ser teletransportado: sin moverse (se permite girar la cabeza), sin romper, colocar ni interactuar, e invulnerable. Se usa setGravity(false) y se restaura al descongelar. Cuando todos están teletransportados, inicia una cuenta regresiva configurable (10 s) con título en pantalla y sonido en los últimos 5 s. Al llegar a 0 se descongela a todos y recién ahí arrancan el reloj central, la gracia y el borde. Si un jugador se desconecta o el tp falla (timeout 30 s), se le quita de la espera para no bloquear el inicio. /uhc stop durante STARTING cancela todo, descongela y vuelve a WAITING. Nadie se mueve hasta que termine la cuenta regresiva, y la gracia y el borde empiezan en 0:00 al descongelar."
- **L2** (implementation, T1): `GameState` gained `STARTING` + `isStarting()`; `GameManager.start()` only enters `STARTING`, and `enterState` starts the clock exclusively on `GRACE`. `stop()` maps `STARTING → WAITING` and other active states → `ENDED`. Tests updated to insert `transitionTo(GRACE)` after `start()`.
- **L3** (implementation, T2): `StartConfig(countdownSeconds, teleportTimeoutSeconds)` validates positivity; `fromConfig` rejects a non-integer node. `config.yml` gained the `start:` section.
- **L4** (implementation, T3): `PlayerFreezer` keeps a `ConcurrentHashMap<UUID, FrozenEntry>` snapshot of gravity/invulnerable; double freeze is a no-op. `FrozenPlayerListener` locks position while keeping yaw/pitch, cancels break/place/interact/interact-entity/damage, and unfreezes on quit. Note: `Entity.hasGravity()` is the API (not `getGravity()`).
- **L5** (implementation, T4): `StartCountdown` shows `totalSeconds` immediately, then each remaining second, plays the start display at 0, and cancels stale tasks. `BukkitCountdownDisplay` plays the pling sound when `secondsRemaining <= 5`.
- **L6** (implementation, T5): `PlayerSpawner` gained a `default spreadOnlinePlayers(onPlaced, whenDone)` so implementations that cannot report placements still work; `MatchSpawner` overrides it, freezes each placed player on the main thread, and applies `orTimeout(teleportTimeoutSeconds)`. `DefaultMatchStarter` aborts to `WAITING` on spawn error/no placement and ignores a spread that completes after `/uhc stop`.
- **L7** (implementation, T6): `UhcCommand` now depends on `MatchStarter` and maps `StartEvent`s to messages; `UhcMain` wires `PlayerFreezer`, `FrozenPlayerListener`, `StartCountdown`, `BukkitCountdownDisplay`, `MatchSpawner` and `DefaultMatchStarter`, and cancels/unfreezes on disable.
- **L8** (verification): `mvn -q test` → 77 tests, 0 failures. `git diff --check` clean. Test-first note: T1/T2/T4/T5/T6 were written test+build in the same batch; RED was only observed for T3 compile/runtime failures (missing `hasGravity`, `PlayerMoveEvent` null world, `ItemStack`/`RegistryAccess`). The place-block branch of `FrozenPlayerListener` has no unit test because `BlockPlaceEvent` needs a real `ItemStack`; the cancel logic is identical to the tested block-break branch.
- **L9** (self-review fix): `/uhc stop` during the teleport spread could leave players frozen when their teleport settled after the stop. `handleSpreadComplete` now calls `freezer.unfreezeAll()` when the state is no longer `STARTING`; commit `36d1dbb`, covered by `latePlacementsAfterStopAreUnfrozenAndDoNotStartCountdown`.
- **L10** (native assessment): `gentle-ai review assess --base-ref 1b50cc9 --committed-only` → `medium` / `under_budget`, `review_due: false`. Risk line: item 4 (async teleport/timeout completion and main-thread freeze ordering), which triggers one independent verifier.
- **L11** (user request, verbatim, RF-04b adjustment): "Otro ajuste en este si puedes aplicarlo rapidamente, al hacer el freeze aplica regeneracion a todos los juadores durante la cuenta regresiva del tp"
- **L12** (implementation, T7/S9): `PlayerFreezer` gained `onFreeze`/`onUnfreeze` lifecycle hooks; `UhcMain` freezes with `PotionEffectType.REGENERATION` (amplifier 0) for `teleport-timeout + countdown + 5` seconds and removes the effect on unfreeze, including the quit and `/uhc stop` paths. Tests: `PlayerFreezerTest` lifecycle-hook cases; `mvn -q test` → 79 tests, 0 failures.
- **L13** (verifier blocker, fixed): the independent verifier found that a spread settling after `/uhc stop` could drive the *next* start's countdown (`start → stop → start → stale whenDone`), entering GRACE before the current teleports finished and leaving players frozen in GRACE; it also left late placements frozen in WAITING. Fix: `DefaultMatchStarter` keeps a monotonically increasing `generation`; `start` captures `attempt`, `handlePlaced`/`handleSpreadComplete`/`finishStart` ignore any callback whose attempt differs, `stop` and `abort` bump the generation, and a stale attempt no longer touches the current freeze set. Regression: `StartAttemptIsolationTest` (the verifier's probe, fails on `36d1dbb`) plus `latePlacementsAfterStopAreIgnored`.
- **L14** (verification): `mvn -q test` → 80 tests, 0 failures; `git diff --check` clean.
