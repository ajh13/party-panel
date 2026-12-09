# Inventory updates while Equipment is open

This compares the parent member-panel branch `a304a21` with the equipment-slot change `4b15980`. The real player card is expanded with Equipment selected, 11 worn slot icons and one visible quiver-ammo icon. The fixture warms the real RuneLite 1.13.9 image and sprite caches with synthetic images. Both versions receive the same inventory-only party message through the real card update method. The member's worn items, quiver contents, and banner values stay constant.

The harness counts calls into the item manager's image cache and RuneLite's deferred client-thread callbacks. A dedicated worker drains all queued client image callbacks between updates, and the Swing event queue drains any resulting work. Both versions include the same worker handoff. Wall time includes both threads. CPU and allocated bytes are counted on the Swing event-dispatch thread. The test excludes decoding the incoming delta, network transport, game sprite production, and native window painting. Measurements use six fresh JVMs per revision in alternating orders, with 1,200 warmup and 5,000 measured updates per fork, a 512 MiB heap, and G1 GC.

The separate correctness check exercises all twelve grid positions, anchors, borders, and insets. It also checks quiver visibility when ammo is unchanged, distinct requests with equal item values, replacement before a pending icon loads, a late slot placeholder, and shortening a nonempty equipment array.

## Reproduce

Run from this directory in PowerShell 7 using the cached JDK 11 dependencies from the project's Gradle test task. Supply the fork checkout's path to `prepare.ps1 -Repository` if it differs from the default. The parent and PR commits must be available in that checkout.

```powershell
.\prepare.ps1
.\run.ps1 -CheckOnly
& "$env:JAVA_HOME\bin\java.exe" "@build/smoke.args"
.\run.ps1 -Output .\my-results.csv
```
