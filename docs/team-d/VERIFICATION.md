# HW8 Team D verification

Verified 2026-12-04 against code commit 7d6ddb1, based on shared
NewDatabaseManagerRefactor 4ecac55. Team D implements c/d; Team B g/h stubs
remain outside this feature branch's implementation scope.

```sh
./gradlew test build unitTest integrationTest jacocoTestReport jacocoUnitTestReport
```

| Check | Measured result |
| --- | --- |
| Complete test task | 561 discovered: 541 passed, 20 existing g/h tests disabled |
| Unit task | 436 discovered: 429 passed, 7 existing g/h tests disabled |
| Integration task | 125 discovered: 112 passed, 13 existing g/h tests disabled |
| Failures/errors | Zero in all three tasks |
| Build and executable JAR | Passed |
| Complete-suite method coverage | 507/514 = 98.64% |
| Unit-task method coverage | 507/514 = 98.64% |
| New c/d methods | Covered in both reports |

The seven uncovered methods are MissionHistoryStore.createTable, record, and
findForAgent; MissionHistoryEntry construction; MissionHistoryView.section;
AssignmentRules.requireAssignable; and AppController.missionHistory. These are
Team B's pre-existing g/h stubs. The 20 disabled tests are their draft tests,
including the agent status form contract. No tests/methods were excluded or
reclassified to improve coverage. This branch does not meet the whole-project
100% target until that separate implementation is completed and verified.

## Unit evidence

MissionBriefHandlerTest uses mocked HTTP exchanges and AppController; controller,
RecordEditor and JDBC tests verify referring ID, permissions, literal fields,
bound parameters, generated ID, and both audit writes. UnreadIndicatorTest uses
mocked account/message stores and checks only the authenticated recipient is
queried and that no markAsRead call occurs. HtmlPage tests cover authenticated,
empty and unavailable notification states. Existing account/session tests remain.

## Integration and adversarial evidence

MissionBriefStoreIntegrationTest checks atomic record/link/audit and retained
mission assignments. MissionBriefNotificationsIntegrationTest exercises:

- Actual GET form and POST redirect, exact path-derived mission ID, ignored forged
  missionId field, escaped labels and preserved multiline text.
- Anonymous/standard users, forged admin field, nonexistent/invalid mission URLs,
  unsupported methods, invalid date, retained fields and no unintended writes.
- Forced UPDATE/MISSION audit failure: new brief/link and prior CREATE audit all
  roll back while the original mission assignments remain intact.
- Twelve concurrent HTTP append requests: every brief remains linked exactly once,
  original agents remain assigned, and all 24 write audit events persist.
- Delivery after recipient login: next menu, record list/detail and message form
  show the recipient's indicator. Other users and administrators do not receive it.
- Forged recipient query parameters, unauthorized message opening, no read flag
  changes from listing/notification, and count cleared by authorized reading.
- Persisted unread state after server restart and count shown/cleared on the next
  terminal menu; terminal mission view creates a linked brief through the same store.

A concurrent test exposed nested-reader lock contention in MissionManager.
The compatibility fix loads the mission and assignments through one connection,
closes statements, binds lookup values, and preserves explicit storage failures.
The regression and existing mission-manager tests pass.

## Packaged system test

The built TopSecret.jar was launched in a disposable directory with copied data,
using real terminal bootstrap and login. It passed first admin/new user creation,
-web startup, mission creation, scoped brief form/save, forged mission-field
rejection, persisted junction/audit checks, standard-user denial, recipient-only
new message indicator and read/clear. A separate terminal was logged in before a
web delivery; its next main menu displayed the new-message count.

Reports are under build/reports/tests and build/reports/jacoco. Temporary system
harnesses/logs are outside the repository. Each other member must run their own
system test. Method coverage and these tests do not guarantee absence of all bugs.

## Additional release stress check (2026-12-04)

A clean rerun of all six Gradle tasks reproduced the counts above with zero
failures. A packaged application stress harness then appended 64 new briefs
using eight concurrent clients and 10 KB bodies, with literal SQL/HTML payloads
in titles. All 65 links (including the original), unique brief IDs, original
agent assignment and 65 UPDATE/MISSION audit events were preserved. Forty
messages delivered using four concurrent clients produced the exact recipient
unread count, remained invisible in the sender notice, and cleared on reading.
The temporary harness used disposable data and is not part of the submission.

Documentation review replaced the superseded shared wireframe with current
implemented screens, removed the unrelated root test.txt, and corrected the
shared ERD to show only the ten created tables. Team B's planned history entity
remains in its work plan until implemented. No production/test code changed.
