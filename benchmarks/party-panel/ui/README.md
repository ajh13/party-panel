# Expanded party inventory on energy updates

This fixture measures the Swing update for one established member whose Inventory tab is expanded. It calls the actual plugin's PartyPanel dispatch, PlayerPanel, widgets and getters against the same prebuilt PartyData events and a real mutable PartyPlayer. The unmodified upstream dispatcher itself forces the banner-recreation flag on existing members. Each incremental revision follows its ordinary event-specific panel update.

## Combined change comparison

Each value is the median of six fresh JVMs, one for each ordering of the three revisions. Ranges are the observed per-fork minima and maxima. The raw CSV contains all samples.

| Revision | Wall µs/update (range) | EDT bytes/update | EDT CPU µs/update | Total collections |
| --- | ---: | ---: | ---: | ---: |
| Upstream `056b0cf` | 118.872 (109.472–124.001) | 53,786.51 | 116.536 | 17 |
| First draft `e08da8e` | 0.778 (0.596–0.934) | 227.53 | Below timer resolution | 0 |
| Final combined change `b826793` | 0.680 (0.605–1.296) | 227.52 | Below timer resolution | 0 |

The final median took about 1/175 of the upstream wall time and allocated 99.58% fewer EDT bytes. The two optimized time ranges overlap and their allocations are effectively the same. The Windows thread CPU counter advanced in 15.625 ms steps. Each 12,000-update optimized sample reported zero or one step, so the two optimized CPU measurements cannot resolve a meaningful difference.

## Standalone stacked UI change

[Draft UI PR #7](https://github.com/ajh13/party-panel/pull/7) uses the same benchmark. Six alternating A/B and B/A pairs compare the actual base of that PR to the PR head, with the upstream tab-group creation and detail widget implementations in both. All 12 new samples are recorded in `stacked-raw.csv`.

| Revision | Wall µs/update (range) | EDT bytes/update | EDT CPU µs/update | Total collections |
| --- | ---: | ---: | ---: | ---: |
| Model-only base `593ea1c` | 121.002 (110.342–138.866) | 53,814.40 | 121.094 | 15 |
| Incremental UI `a304a21` | 0.624 (0.607–0.941) | 227.52 | Below timer resolution | 0 |

The incremental UI took about 1/194 of the model-only base's median wall time and allocated 99.58% fewer EDT bytes for this one operation. Listener checks recorded 100 real energy-label changes per revision and confirmed 2,800 inventory-slot adds/removes on the base versus zero on the UI branch.

## Fixture

- One named member uses world 325 and the Ancient spellbook, with initialized Stats and no avatar or equipped items. Seven sharks, four prayer potions, a spade, coins and law runes occupy 14 of the 28 inventory slots.
- RuneLite 1.13.9's ItemManager, SpriteManager and AsyncBufferedImage implementations are used. Five item image keys contain synthetic, fully loaded images; normal quantity/stackable lookup and label binding are exercised. Setup discovers 114 required sprite IDs against a temporary recording cache, populates the manager's real cache with synthetic 32×32 pixel fixtures and restores it before validation and measurement. Price/stat network scheduling is suppressed.
- In each fresh headless JVM, a separate 100-update validation attaches container listeners to the selected Inventory and a property listener to the Run Energy text. Every version delivered 100 energy changes. Upstream removed and added 2,800 labels; each optimized version recorded zero label additions and removals. Listeners are removed before warmup.
- The Swing EDT cycles run energy through 0–99. Each operation updates the scalar model field immediately before dispatch to simulate an already-applied network event. The dispatcher and mutable PartyPlayer are real; there is no websocket, game-client decoding, full model-update pipeline, rendered display, FPS measurement, or timed reflection. Each revision uses a separately compiled direct dispatcher.
- After settling construction callbacks, the fixture performs 6,000 warmup and 12,000 measured updates in blocks of 100. Each block schedules its successor behind that block's queued sprite callbacks on the EDT. The window includes the final block's callback turn, EDT allocations and EDT CPU. Clock/latch setup, class loading, asset preparation and functional probes precede timing. Garbage collections count process-wide events during each measured window.
- The host used an Intel Core i7-12700K with 20 logical processors available and Windows x64 kernel build 26200. The JVM was Eclipse Temurin 11.0.32.1+1 with a 384 MB fixed heap and G1 GC. Wall-clock measurements include scheduling and can vary with hardware and game workload.

## Reproduction

Use PowerShell 7, a JDK 11 on PATH, a Git clone containing the revision objects and a Gradle dependency cache containing the exact artifacts listed in `classpath.txt`. The list preserves the order and artifact hashes used for this run. The script exports each revision to a fresh temporary directory and compiles its complete production source and the harness. It leaves the Git checkout unchanged.

```powershell
./run.ps1 -CheckOnly
./run.ps1 -Output ./raw-repeat.csv
./run.ps1 -PairBase 593ea1c -PairHead a304a21 -Output ./stacked-repeat.csv
```

The default repository is the current benchmark checkout. Use `-Repository` to override it. Supply `-DependencyCache` to point to an alternative Gradle modules-2/files-2.1 directory. For an upstream-style base and incremental candidate, pass `-PairBase` and `-PairHead` together to use six alternating A/B and B/A orders instead.
