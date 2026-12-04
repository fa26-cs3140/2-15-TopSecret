# HW8 i portrait verification

Verified source `34d49c3`, including shared `6e61ddf`. Feature i is complete on
team-d-hw8-agent-portraits. [Whole-project results](../../../VERIFICATION.md):
618 tests pass (483 unit, 135 integration), zero skips/failures/errors; test/build
succeed. Both method reports cover 564/564 methods (100%).

Nine portrait tests pass: six unit tests for parsing, disk storage and mocked HTTP;
three integration tests for real HTTP sessions, SQLite agent identity and disk.
All 13 methods in AgentPortraitStore, AgentPortraitHandler and PortraitUpload
are covered in both unit and complete-suite reports. No coverage exclusion or
test reclassification was introduced.

- PNG/JPEG normalization, separate agents, replacement and persistence on restart.
- Filename traversal ignored; decoding determines format, not filename or MIME.
- Malformed/empty/duplicate multipart, oversized upload, unsupported format and
  excessive image dimensions rejected while preserving previous image bytes.
- Anonymous redirect, standard-user denial, missing agent/file, unsupported method.
- Disk failure returns 503; failed replacement leaves the prior portrait intact.
- 32 simultaneous integration-test replacements leave one complete PNG, no debris.
- Packaged app: real account bootstrap/login, form/upload/display, disk recovery,
  invalid replacement, traversal filename, 64 simultaneous replacements with PNG
  CRC/decompression checks, unchanged key file and persisted image after restart.
- Deterministic malformed-input probes: 1,000 mutated image and 3,000 multipart
  cases produced no unexpected runtime exceptions.

Images are Git-ignored disk files; no portrait column/BLOB/table is added to
SQLite. Save requires a filesystem supporting same-directory atomic moves.
Limits and nonrequirements (no delete/orphan cleanup UI) are in DESIGN.md.

Shared mission migration/status guards, readable selectors and missing coverage
were also corrected and tested; these compatibility changes are documented in
the whole-project verification and WORK-PLAN.md. Earlier shared test failures
were resolved by integrating teammates' fixes plus these regressions. Each member
must still run their own system test on the merged submission version.
