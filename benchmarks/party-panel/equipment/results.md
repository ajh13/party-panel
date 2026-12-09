# Equipment refresh benchmark results

One update is an inventory-only message while Equipment is open and all 11 worn slots plus quiver ammo remain populated. Each value is the median of six fresh JVMs per revision. Parent and PR alternated order, with 1,200 warmup and 5,000 measured updates per fork.

| Revision | Elapsed µs/update (min–max) | EDT CPU µs/update | EDT bytes/update | Cached image lookups/update | Deferred image callbacks/update |
|---|---:|---:|---:|---:|---:|
| Parent `a304a21` | 1,042.15 (1,029.91–1,221.86) | 500.00 | 460,664 | 12 | 12 |
| Equipment change `4b15980` | 13.33 (13.05–15.11) | 9.38 | 784 | 0 | 0 |

The raw measurements are in `results.csv` and the reproduction steps and scope are in `README.md`.
