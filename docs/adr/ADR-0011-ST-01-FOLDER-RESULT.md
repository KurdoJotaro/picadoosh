# ADR-0011 — ST-01 physical target evidence

- Date: 2026-12-04
- Status: **ST-01=A SELECTED / RELEASE MUTATION NOT AUTHORIZED** (2026-12-13)
- Scope: ST-01 / M0-FOLDER-01, T-01, T-13, T-14

## Evidence

On Xiaomi 14T / Android 15 / HyperOS, the isolated ST-01 package moved and undid one fixture JPEG and one fixture MP4 through both approved layouts. A is `DCIM/Silinecekler/`; B is `Pictures/Silinecekler/` for images and `Movies/Silinecekler/` for video. User and Android system approvals were separate for every mutation. Journal-before-dispatch, stable URI/MediaStore ID, owner, postflight, and synthetic SHA checks passed. App cancellation and system denial caused no mutation.

## Decision boundary

The original A/B feasibility evidence remains historical. On 2026-12-13 the user selected **A: `DCIM/Silinecekler/` for both photos and videos** as the sole product target. B remains a historical comparison, never a production fallback. This selection does not authorize real-personal-media testing or release mutation. Separate product-flow acceptance and T-14 gates remain required. Copy-delete, delete, trash, overwrite, fallback, and automatic retry remain prohibited.

## Limits

The device evidence is not a general Android/OEM guarantee. Disposable AVD, reboot/process-death, collision, stale/permission-revoke, cross-volume, and release real-media mutation remain NOT RUN or closed by existing policy.
