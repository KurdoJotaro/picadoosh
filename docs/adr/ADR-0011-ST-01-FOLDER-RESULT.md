# ADR-0011 — ST-01 physical target evidence

- Date: 2026-12-04
- Status: **EVIDENCE COMPLETE / USER DECISION REQUIRED**
- Scope: ST-01 / M0-FOLDER-01, T-01, T-13, T-14

## Evidence

On Xiaomi 14T / Android 15 / HyperOS, the isolated ST-01 package moved and undid one fixture JPEG and one fixture MP4 through both approved layouts. A is `DCIM/Silinecekler/`; B is `Pictures/Silinecekler/` for images and `Movies/Silinecekler/` for video. User and Android system approvals were separate for every mutation. Journal-before-dispatch, stable URI/MediaStore ID, owner, postflight, and synthetic SHA checks passed. App cancellation and system denial caused no mutation.

## Decision boundary

This ADR records feasibility only. It does not choose A or B as the production default. The user must select the default before any real-media release behavior is enabled. Copy-delete, delete, trash, overwrite, fallback, and automatic retry remain prohibited.

## Limits

The device evidence is not a general Android/OEM guarantee. Disposable AVD, reboot/process-death, collision, stale/permission-revoke, cross-volume, and release real-media mutation remain NOT RUN or closed by existing policy.
