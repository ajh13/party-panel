# Party Panel performance measurements

Each row compares a change with the commit it builds on. Times and allocations are medians per operation on the same Windows machine, using Eclipse Temurin 11.0.32.1, RuneLite 1.13.9 and an Intel Core i7-12700K.

| Workload | Base → change | Wall time, before → after | Allocated bytes, before → after | Raw measurements |
| --- | --- | ---: | ---: | --- |
| Apply an energy-only delta to an initialized member with 28 occupied inventory slots | `056b0cf` → `593ea1c` | 657.52 → 4.05 ns | 1,848 → 0 | [Model CSV](model/split-a.csv) |
| Display an energy change while Inventory is open with 14 occupied slots | `593ea1c` → `a304a21` | 121.002 → 0.624 µs | 53,814 → 228 | [Inventory UI CSV](ui/stacked-raw.csv) |
| Handle an inventory-only change while Equipment shows 11 worn items and quiver ammo | `a304a21` → `4b15980` | 1,042.15 → 13.33 µs | 460,664 → 784 | [Equipment CSV](equipment/results.csv) |
| Close and reopen an expanded member card, returning to Inventory | `4b15980` → `ea8f7e4` | 216.58 → 12.42 µs | 110,305 → 3,222 | [Tab CSV](tabs/split-d.csv) |

The first workload measures the Java thread applying the model update. The other three measure Swing-thread allocation. The equipment workload's elapsed time includes draining its simulated client-thread queue. These are different operations and their savings should be interpreted individually. Frame time, live network delivery, first-open cost and retained memory were outside these tests.

## Reproduce the split comparisons

Use a regular clone of `ajh13/party-panel` with the remote branches fetched, check out `bench/party-panel-performance`, and run the commands below from this directory in PowerShell 7. Use a JDK 11 on PATH and set `JAVA_HOME`. The first command runs the repository’s Gradle tests with the same RuneLite version used for the benchmarks. The UI fixture includes the exact dependency paths for the recorded run.

```powershell
../../gradlew.bat -p ../.. -I benchmarks/party-panel/pin-runelite.gradle --no-daemon test writePartyBenchmarkClasspath
./model/run.ps1 -Revisions @('056b0cf','593ea1c') -ClasspathFile ../../build/party-panel-benchmark-classpath.txt -Forks 4 -Output ./model-repeat.csv
./ui/run.ps1 -PairBase 593ea1c -PairHead a304a21 -ClasspathFile ../../build/party-panel-benchmark-classpath.txt -Output ./ui-repeat.csv
./equipment/prepare.ps1
./equipment/run.ps1 -CheckOnly
./equipment/run.ps1 -Output ./equipment-repeat.csv
./tabs/prepare.ps1 -Revisions @('4b15980','ea8f7e4')
./tabs/run.ps1 -Revisions @('4b15980','ea8f7e4') -CheckOnly
./tabs/run.ps1 -Revisions @('4b15980','ea8f7e4') -Output ./tabs-repeat.csv
```

Each fixture directory explains its inputs, validation and counters. The [model](model/README.md), [inventory UI](ui/README.md) and [tab](tabs/results.md) reports also compare the original 4.0 base with the two commits in the combined draft. The [equipment fixture](equipment/README.md) includes a separate regression check for delayed item images.
