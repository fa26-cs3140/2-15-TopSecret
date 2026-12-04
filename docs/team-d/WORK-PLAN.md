# Team D HW8 completion and remaining backlog

Features c and d are implemented: mission-scoped brief forms in web/terminal,
atomic link/audit persistence, and authenticated unread indicators at the next
HTML render or terminal menu. Existing forms and messaging services are reused.
The prioritized design and acceptance contract are in hw8/PLAN.md and
hw8/DESIGN.md. Tests cover validation, permissions, rollback, concurrency,
recipient isolation, restart persistence, and the packaged application.

Compatibility changes: RecordEditor.Store gains createLinkedBrief; its sole
production implementation is SqliteRecordStore. MissionManager reads now use
one connection for the record and junctions, with bound query values and closed
statements. PageHandler shares the unread supplier with edit/mission-brief forms;
MessageService supplies unreadCount through the authenticated inbox.

Team B g/h stubs remain outside this feature scope. Their 20 disabled tests and
seven uncovered methods prevent a claim of overall 100% method coverage. The
other HW8 feature owners must merge and verify their own implementations.
Shared wireframes now cover the implemented HW8 branch, including c/d. The old
HW7 wireframe is superseded and removed. Team B agent wireframes remain a
clearly labelled plan until g/h is implemented.
