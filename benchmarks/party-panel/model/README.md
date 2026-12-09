# Party Panel member-model benchmark

An energy-only update for an already initialized member with 28 occupied inventory slots took a median of 691.15 ns on upstream, 3.64 ns before the cleanup, and 4.04 ns after the cleanup. Both incremental revisions preserved the inventory array and eliminated all 28 metadata lookups and all measured thread allocation.

| Revision | Median ns/update | Range of fork medians, ns/update | Bytes/update | Metadata lookups/update |
| --- | ---: | ---: | ---: | ---: |
| Upstream `056b0cf` | 691.1548 | 680.2848–718.4208 | 1,848 | 28 |
| Incremental before cleanup `e08da8e` | 3.6360 | 3.5796–3.7760 | 0 | 0 |
| Incremental after cleanup `b826793` | 4.0424 | 4.0380–4.4628 | 0 | 0 |

Each value is the median of five fresh JVMs. Each JVM ran 300,000 warmup updates, then seven batches of 250,000 timed updates. Revisions ran serially and the first revision rotated each round. The full 35-batch time ranges for the three revisions were 675.49–804.60, 3.56–16.51 and 3.93–18.82 ns/update. Allocation and lookup counts were constant across all measured batches.

## Workload

The driver alternates run energy between 90 and 80 on RuneLite’s accumulated member object, uses two prebuilt energy-only events, calls the corresponding production model method, and consumes and verifies the resulting energy on every iteration via a batch checksum. The initial member hydration is excluded. Inventory IDs span 1000–1027 with quantity one, active prayers are an empty set, and the fixture has no equipment, pouch or quiver data. The driver verifies the expected number of metadata lookups and whether the inventory array was replaced.

All plugin production sources and resources come directly from each Git revision. Only the direct-call harness adapter changes to match the upstream and incremental method signatures. RuneLite’s real `ItemManager.getItemComposition` delegates to a synthetic game client returning a constant definition with a direct lookup counter. Generated game API methods avoid argument-array allocations from reflection proxies during timing. This measures model work with cheap metadata access. Live cache behavior, network delivery, event construction, Swing and rendering are outside the timed section.

The timed batch includes the member energy assignment and result consumption. The direct-call adapter is excluded from inlining to prevent the JVM from optimizing the model update together with the surrounding synthetic loop. The underlying model code receives normal HotSpot optimization. Allocation uses the current thread’s `com.sun.management.ThreadMXBean` counter.

## Reproduction

Run `./run.ps1` in PowerShell 7 with `git`, `java` and `javac` available. It accepts `-Repository`, `-GradleCache`, `-Forks`, `-Warmup`, `-Operations`, `-Samples` and `-Output`. The repository needs all three commits. The local Gradle cache needs RuneLite 1.13.9, its dependencies, Lombok 1.18.20 and Javassist. The runner exports and compiles sources under a temporary directory.

The recorded run used Eclipse Temurin 11.0.32.1+1, Windows NT 10.0.26200 and an Intel Core i7-12700K. JVM options included `-Xms256m -Xmx256m -XX:+UseSerialGC -Xbatch -XX:ActiveProcessorCount=2`. Application and other desktop activity were not globally controlled.

The raw CSV records elapsed nanoseconds, allocated bytes, lookup count and checksum for each batch. Divide the corresponding total by the operation count, take the median within each fork, and then take the median across forks to reproduce the table.
