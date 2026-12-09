# Member tab benchmark results

Each row gives the median of six independent JVMs per revision. A cycle is one expanded → collapsed → expanded interaction using the real banner listener with Inventory selected. Timings include the subsequent Swing callbacks. Each fork ran 3,000 warmup and 10,000 measured cycles.

| Revision | Wall time, µs/cycle (min–max) | EDT CPU, µs/cycle | EDT allocation, bytes/cycle (min–max) | Additional AWT invocations/cycle |
|---|---:|---:|---:|---:|
| Upstream `056b0cf` | 313.76 (310.59–325.81) | 309.38 | 147,921 (147,741–148,049) | 8 |
| First draft `e08da8e` | 212.27 (208.44–237.41) | 208.59 | 110,354 (110,153–110,876) | 8 |
| Cleanup `b826793` | 12.88 (12.46–18.18) | 12.50 | 3,226 (3,198–3,263) | 0 |

From the first draft to the cleanup, median wall time fell 93.9%, EDT CPU fell 94.0%, and EDT allocation fell 97.1%. All six forks agreed on the direction of each change. The final revision retained its tab group across both presses and dispatched zero additional AWT invocation callbacks per cycle.

The headless fixture uses real Swing components and warmed RuneLite 1.13.9 caches with 14 occupied inventory slots. These measurements exclude painting on a native window and generation of real game sprites. The shared test ran under Adoptium JDK 11 on Windows. The raw per-fork values are in `results.csv`; setup and reproduction commands are in `README.md`.
