# ADR-0002 — Personal-use first (DIST-01)

Status: **ACCEPTED — USER DECISION A** · 2026-10-31  
Worker: `planning-licensing-worker` · commit `none`

## Decision
Initial target: a single user's Xiaomi 14T. No APK/store or public Git releases planned. Private Git repository is only a cautious, reversible **planning default**, not a user-chosen permanent visibility preference. The project's own license remains `UNDECIDED`. All third-party code/model licenses continue to apply. No distribution without separate human approval (REL-01).

## Consequences
- Preserve model/weights/tokenizer/assets provenance independently.
- Prioritize licenses permitting future distribution, but do not automatically exclude GPL for private research references; concrete integration reviewed separately.
- No public source/CI secrets/media or bundled restricted pretrained weights.
- Revisit license, NOTICE/SBOM and public repo settings only when release becomes an actual goal.

## Sources
https://www.gnu.org/licenses/gpl-faq.en.html ; https://choosealicense.com/no-license/ ; https://www.apache.org/foundation/license-faq
