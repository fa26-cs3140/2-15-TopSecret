# HW8 Team D verification

Verified 2026-12-07 against code commit `0ec8fa5`, including shared
NewDatabaseManagerRefactor `69f02ac`. Team D c/d and Team B completed g/h are
integrated. All formerly disabled g/h tests are enabled.

```sh
./gradlew clean test build unitTest integrationTest jacocoTestReport jacocoUnitTestReport
```

| Check | Measured result |
| --- | --- |
| Complete test task | 563 passed, zero skipped |
| Unit task | 438 passed, zero skipped |
| Integration task | 125 passed, zero skipped |
| Failures/errors | Zero in all three tasks |
| Build and executable JAR | Passed |
| Complete-suite method coverage | 521/521 = 100% |
| Unit-task method coverage | 521/521 = 100% |
| New c/d methods | Covered in both reports |

No tests, methods or classes were excluded or reclassified to improve coverage.
A Mockito unit regression verifies current and past mission labels in agent
details, covering the history-formatting method previously reached only through
integration tests. Coverage is method coverage, not a guarantee of correctness
or completion of features absent from the code.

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

## Integrated release stress check (2026-12-07)

The packaged application passed 64 concurrent brief additions with eight clients,
10 KB bodies and literal SQL/HTML payloads. Every new link, generated brief,
original agent assignment and expected UPDATE/MISSION audit event remained.
Forty messages delivered with four concurrent clients produced the exact
recipient unread count, remained absent from the sender notice, and cleared on
reading. Disposable data was used; temporary harnesses are not submitted.

The same workflow verified Team B integration: agent detail shows current mission
history; inactivating the agent removes current assignments while preserving
past history. A subsequent mission-scoped brief save preserves that empty agent
assignment and retained mission history.

The shared and Team D ERDs now include all eleven created tables. Shared/Team D
class diagrams are regenerated from compiled combined declarations. Wireframes
reflect implemented agent status/history and c/d. The superseded HW7 wireframe
and unrelated root test.txt are removed; supporting references for existing
cipher, credentials and file-handler classes remain relevant.

Features a/b/e/f/i are still absent from the fetched shared source and remain
team handoffs in DELIVERABLES.md. These passing results establish the integrated
c/d and g/h behavior tested here, not completion of every HW8 feature. Each member
must still personally run their system test. The PR is reviewed separately and
is not merged automatically.
