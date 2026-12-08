# HW8 deliverables and submission handoff

Team D: c mission-scoped brief creation, d new-message indicator, i disk portraits.
Integrated shared base: NewDatabaseManagerRefactor d0e6725.

| Checklist | Current evidence |
| --- | --- |
| Class UML | Shared and Team D PDFs regenerated from compiled declarations and reviewed relationships |
| ERD | Shared and Team D PDFs cover eleven actual tables; no column details in ERDs; disk portraits explained separately |
| Wireframes | Shared, agent and Team D PDFs cover mission rules/status, linked briefs, notices, audit filter/sort, JSON, status/history, portraits |
| Other documentation | Current run instructions, schema notes, ownership, validation evidence and limits; superseded version PDFs absent |
| Tests/coverage | 651 pass, zero skips/failures; unit/integration separate; both method reports 568/568 (100%) |
| Features | a/b/c/d/e/f/g/h/i present in combined source and exercised |
| Contribution/commits | Focused feature commits preserve teammates' history; personal contribution grading remains a course decision |
| Individual system test | This run verifies the packaged app; every member must personally repeat a system test/check-in |

Ownership: Zaid a/b, Mike e/f, Dillon g/h, Vrisag c/d/i. Supporting shared fixes
include mission migration/inactive-assignment safety, readable selectors and
regressions; details are in WORK-PLAN.md. No teammate feature was removed.

Passwords stay ciphered in per-user files. Portrait PNG files are Git-ignored
under data/portraits; back them up alongside SQLite and credentials. No portrait
schema field is added. Audit filter input is handled as data, not SQL syntax.
JSON export is authenticated and limited to the selected mission's briefs.

Before submission: review/merge this branch, rerun tests/build and coverage on the
exact submission commit, and confirm every member's personal system test. The country lookup, terminal toggle feedback and malformed-status findings are
fixed. The confirmed prior account-flow gap, terminal editing, startup/help handling and
legacy import-path bug are now fixed and verified in VERIFICATION.md. Passing tests and
method coverage do not prove the absence of every bug or guarantee a grade.
See VERIFICATION.md and hw8/portraits/VERIFICATION.md for exact measured checks.
