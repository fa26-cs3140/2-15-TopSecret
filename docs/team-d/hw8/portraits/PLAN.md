# HW8 i: agent portrait plan and acceptance contract

Owner: Team D. Branch from shared 6e61ddf. Scope is web-only image upload,
server-disk storage, and display on the agent detail page, without JavaScript.

1. Reuse authenticated sessions and administrator edit permissions. All logged-in
   users may view portraits; only administrators can replace them.
2. Keep images outside SQLite under data/portraits/<agent-id>.png. Derive the
   filename from the validated existing agent ID; never trust uploaded paths.
3. Accept bounded multipart PNG/JPEG uploads, check decoded dimensions before
   decoding pixels, and re-encode as PNG. Reject other formats, invalid data,
   excessive dimensions, missing/duplicate parts, and oversized bodies.
4. Atomically replace a portrait only after full validation. Failed uploads keep
   the previous portrait. Missing files show a normal no-portrait state.
5. Keep storage and upload parsing separate from the HTTP adapter. Unit-test
   boundaries and use real HTTP/filesystem integration tests for complete flows.
6. Update shared UML/ERD/wireframes and current run/storage documentation. No
   portrait table/column is needed: association is the existing agent ID.

Acceptance: upload/display/replacement/restart; two agents remain independent;
forged filename cannot traverse paths; permissions, missing/deleted agents,
malformed multipart, wrong image signatures, oversized upload/dimensions,
invalid replacement preserving old bytes, correct response type and no scripts.
Verify the complete shared test/build and both method reports after integration.
Release regressions also check mission status, old-database migration, readable
selectors and constructor/getter/setter coverage.
