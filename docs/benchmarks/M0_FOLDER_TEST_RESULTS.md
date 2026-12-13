# M0-FOLDER-01 — ST-01 Xiaomi Acceptance

Date: 2026-12-04 (Europe/Istanbul)
Device: Xiaomi 14T (`2406APNFAG`), Android 15 / API 35, HyperOS `OS2.0.208.0.VNEMIXM`
Evidence source: isolated `io.github.kurdojotaro.picadoosh.st01` journal and user-visible Android/system confirmations.

## Controlled fixtures

| Kind | Name | Source | SHA-256 |
|---|---|---|---|
| JPEG | `PICADOOSH_M0_02D1_FIXTURE_IMAGE.jpg` | `Pictures/PicadooshM0FixtureSource/` | `0893A95C6D8FF3ABCAB02C54E6334D556112C79EECCA27A38086E32CA8D3F837` |
| MP4 | `PICADOOSH_M0_02D1_FIXTURE_VIDEO.mp4` | `Movies/PicadooshM0FixtureSource/` | `7A6F4A6BE9151EB772ACFD21852FF39E582A2362FAB60D3A85D75FC30F532DF9` |

Both fixtures were owned by the separate fixture-owner package and exercised through the isolated ST-01 package. No personal Picadoosh package, model, index, category database, or user media was used.

## Acceptance matrix

| Case | Result | Evidence |
|---|---|---|
| FOL-01 JPEG → A (`DCIM/Silinecekler/`) | USER-VERIFIED PASS | Same URI/ID, owner and SHA after postflight; Undo returned to source |
| FOL-02 MP4 → A (`DCIM/Silinecekler/`) | USER-VERIFIED PASS | Same URI/ID, owner and SHA after postflight; Undo returned to source |
| FOL-03 JPEG → B (`Pictures/Silinecekler/`) | USER-VERIFIED PASS | Same URI/ID, owner and SHA after postflight; Undo returned to source |
| FOL-04 MP4 → B (`Movies/Silinecekler/`) | USER-VERIFIED PASS | Same URI/ID, owner and SHA after postflight; Undo returned to source |
| FOL-06 app cancel | USER-VERIFIED PASS | No mutation; journal terminal no-mutation result |
| FOL-06 system denial | USER-VERIFIED PASS | No mutation; journal terminal no-mutation result |
| FOL-12 separate Undo | USER-VERIFIED PASS | New operation and `undoOf`; postflight verified |
| FOL-16 physical folder visibility | USER-VERIFIED PASS | User confirmed target visibility on Xiaomi |
| NEG-01/02/03/05/07 | NOT RUN | No risky collision, stale, permission-revoke, restore, or static scan mutation was run on the phone |
| FOL-05/07/08/09/10/11/13/14/15 | NOT RUN | Outside the executed single-fixture acceptance flow |

The isolated journal contained 19 attempts: 14 successful mutation/Undo records and 5 safe declined/denied records; `UNKNOWN=0`. All 14 dispatched records persisted the journal before dispatch. Successful records reported `RETURNED/1`, `TARGET_STATE_VERIFIED`, matched pre/post fingerprint status, and the expected fixture-owner package. The exact URI/MediaStore ID remained stable for the executed cycles.

## Comparison (no default selected)

- A uses one physical folder and has the lowest logical aggregation cost for photo+video.
- B follows media-type-specific Android folders but requires a combined logical view.
- Both passed the executed Xiaomi JPEG/MP4 single-item flow. ST-01 remains **USER DECISION REQUIRED**; this evidence does not enable release real-media mutation.

Disposable AVD acceptance was not run. Process death, reboot, disk-full, cross-volume, multi-select, PNG/HEIC/WebM, and real-user-media tests remain NOT RUN.
