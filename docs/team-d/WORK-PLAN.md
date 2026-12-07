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

Team B's completed g/h changes from shared commit 69f02ac are integrated.
The four shared-document conflicts are resolved. Agent status is persisted,
assignment checks are active, and mission history survives unassignment.
The added Mockito unit regression checks both current and past history labels.
All tests are enabled; both coverage reports now meet 100% method coverage.

Shared and Team D diagrams are regenerated from the integrated compiled code.
Both ERDs include all eleven tables. Current wireframes show agent status/history
alongside c/d; the superseded HW7 wireframe and unrelated test.txt remain removed.
Remaining a/b/e/f/i implementation and each member's system test are team handoffs,
not unfinished c/d work. See DELIVERABLES.md and VERIFICATION.md.
