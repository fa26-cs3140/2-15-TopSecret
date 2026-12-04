# Team D HW8 completion and compatibility work

Team D implements c/d/i: mission-scoped brief forms in web/terminal, atomic
link/audit persistence, authenticated unread indicators at the next page/menu,
and administrator portrait upload with authenticated display and disk storage.
Prioritized acceptance/design contracts are in hw8/ and hw8/portraits/.

Compatibility changes are scoped to preserving these flows and HW8 invariants:
- RecordEditor.Store.createLinkedBrief and SqliteRecordStore append/link/audit
  together. Mission reads use one connection for records/junctions to avoid
  nested-reader lock contention. Existing assignments remain intact.
- Shared unread suppliers reach record, edit, brief and portrait pages.
- Shared base 6e61ddf includes teammates' mission constructor/Boolean fixes and
  g/h validation/history fixes. Their commits are preserved.
- MissionManager adds missing legacy rule/activity columns and enforces inactive
  mission assignment guards/cleanup. Direct agent status updates also retain
  history and remove current assignments. These shared changes close confirmed
  runtime gaps rather than replacing the owners' features.
- FormField retains its existing constructors and gains optional display labels;
  FormView/RecordForms show Moscow Rules/London Rules and Active/Inactive while
  retaining stable posted values. AppController accepts numeric activity from
  existing clients. The terminal toggle no longer assumes mission ID 1 exists.
- Regression/coverage tests cover constructors, setters, audit filters, roles,
  migration and assignment safety. Existing form fixtures explicitly provide
  the now-required mission activity field; assertions remain enabled.

Country lookups now prioritize exact names and reject ambiguous fragments;
terminal status toggles report failed writes, and malformed status values are
rejected before saving. Each has a dedicated regression test.

The final source passes 618 tests and both 564/564 method reports. Class diagrams
are regenerated from compiled APIs; both ERDs cover all eleven tables, with
portraits explicitly outside SQLite. Wireframes cover all nine features. Shared
roster computing IDs/GitHub names are supplied. Current component references
are retained; superseded version diagrams and random test files are absent.

Remaining human actions: review/merge the portrait branch, retest that submission
commit and have every member personally run the system test/check-in. See
VERIFICATION.md and DELIVERABLES.md for evidence and practical limits.
