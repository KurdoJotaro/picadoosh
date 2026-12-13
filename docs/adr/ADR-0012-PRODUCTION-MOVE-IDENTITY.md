# ADR-0012 — Production Move identity and evidence (draft)

- Date: 2026-12-13
- Status: **DRAFT / release activation blocked**
- Links: T-01, T-09, T-13, T-14, ST-01=A, ADR-0006, ADR-0010

## Decision proposed for implementation review

An exact `content://media/<volume>/<collection>/media/<id>` URI, volume, MediaStore ID, owner package, MIME, display name, relative path, size, modified time, volume version and item generation form the selected snapshot. The same fields are checked after Android consent and before dispatch. The target is only `DCIM/Silinecekler/` on that volume with the same display name. Preflight requires full visibility of the destination name collision query. The journal must durably record approval, authorization, checked preconditions and dispatch before the single `RELATIVE_PATH` update. A returned row count alone is not success; postflight checks the exact item and destination. Ambiguity is `UNKNOWN`, without automatic retry. Undo is a new operation linked to a successful forward move, with a fresh snapshot and both approvals.

The synthetic experiment additionally checks a pinned SHA-256. Hashing every personal media file before and after a move has unmeasured latency and I/O cost on a large archive, so this draft does **not** claim equivalent byte proof for production. T-09 permits an on-demand content hash for ambiguous identity; the conditions, resource budget and user-facing `UNKNOWN` flow must be verified before release activation. Neither MediaStore metadata nor a stable ID alone proves that arbitrary file bytes are unchanged. Provider behavior and physical move atomicity are not guaranteed across devices.

Android's API 35 documentation states that `RELATIVE_PATH` can be updated to move the underlying file, subject to a media-compatible top-level directory. `createWriteRequest()` produces an Activity-scoped, non-persistable grant for exact item URIs; receiving the system result does not replace application approval, journal persistence or a fresh preflight. `OWNER_PACKAGE_NAME` can be null or visibility-restricted, so absent owner evidence fails closed rather than being invented. Sources: [MediaStore#createWriteRequest](https://developer.android.com/reference/android/provider/MediaStore#createWriteRequest(android.content.ContentResolver,java.util.Collection)) and [MediaStore.MediaColumns](https://developer.android.com/reference/android/provider/MediaStore.MediaColumns#RELATIVE_PATH).

## Current gate

The pure Kotlin production policy now has an exact-item, read-only preview and foreground session contract. Undo requires a validated successful **production** journal history; a synthetic history cannot authorize production Undo. The system callback records a result but does not dispatch on the UI thread. No main/release UI or production Android write adapter is wired to this contract yet. The existing Android adapter and coordinator default to the synthetic allowlist. Real-media mutation remains unavailable. Product UI, isolated disposable Android acceptance, metadata/backup integration and T-14 staged gates must be completed before this ADR can become accepted and before release activation is considered.
