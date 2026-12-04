# Top Secret

UVA CS 3140 Homework 8 team application with a terminal interface and an authenticated HTML view with administrator record editing.

## Build and run

Use the checked-in Gradle wrapper with a compatible Java installation:

```sh
./gradlew test
./gradlew build
java -jar build/libs/TopSecret.jar
```

Run from the repository root so the application can find `data/key.txt` and its
SQLite database. The terminal prompts to create the first administrator account
when no accounts exist; otherwise it prompts for login. `--change-password`
opens password change after authentication.

```sh
java -jar build/libs/TopSecret.jar -web
```

The web view listens at http://localhost:3002/. Accounts must already exist.
Use `java -jar build/libs/TopSecret.jar -h` for command-line help.
The browser login uses session cookies. The server expires a token after 30
minutes of inactivity and refreshes activity on an authenticated request.
Administrators can create and edit records over the web. Controller-backed content creation/editing and
its audit entry commit together. Detail pages link to related agency records. Countries are listed at /countries
and terminal option 13. Facilities require a Country ID selected from that list.
Country names can be edited and appear dynamically at related facilities.
Existing facilities keep their data during migration and remain unassigned
until a user selects a country.

To administer the running server from the terminal, start both in one process:

```sh
java -jar build/libs/TopSecret.jar -web-admin
```

After terminal login, option 11 searches agency records. Administrators can use
option 12 to list active web tokens and revoke one. The server stops when this
terminal exits.

## Agent messaging

After terminal login, choose **9. Send an agent message**, select an existing agent
by ID, and write the message. A line containing `.` sends; `/cancel` cancels.
Choose **10. My messages** to view messages addressed to your username, matched
case-insensitively to the selected agent's name. No admin privileges are needed,
and admin status does not grant access to another user's inbox.

Messages may be sent before the recipient account exists. For example, a message
to agent Ghost becomes visible when the `ghost` account is created and logs in.
On startup, the app attempts to load the sample TSVs into empty tables.

In the web view, **Messages** opens `/messages`. **Compose Message** opens
`/messages/new`, where an agent dropdown selects the recipient. Opening a message
shows its body and persists its Read indicator; unopened messages remain Unread.
Other users, including administrators, cannot read the recipient's messages.
New account provisioning rejects case variants of existing usernames.

Administrator terminal TSV imports validate the complete file before writing.
All imported records, their CREATE events, and the IMPORT count commit together;
an invalid row, reference, or audit failure rolls back the batch.

## Source layout

- `org.runtime`: application entry point (`TopSecret`).
- `org.controller`: startup, authentication/session navigation and web controllers.
- `org.managers`: shared database and account/audit services.
- `org.model`: data models; `org.model.messaging` contains message storage/service.
- `org.view`: terminal and HTML views.
- `src/test/java/org`: unit and integration tests matching the active packages.

## Verification

```sh
./gradlew test unitTest integrationTest jacocoTestReport jacocoUnitTestReport build
```

The complete suite runs with `test`. The `unitTest` and `integrationTest`
tasks also run separately. See the [Team D verification notes](docs/team-d/VERIFICATION.md)
for the Homework 8 test results and remaining shared dependencies.

## Documentation

See the [documentation index](docs/README.md) for current component references.
[Team D documentation](docs/team-d/README.md) includes messaging, account/audit
schemas, the prioritized backlog, test evidence, and current design diagrams.
Older Team D plans and duplicate diagrams were removed; Git retains their history.
The current [system UML](docs/HW8-ClassDiagram.pdf),
[entity-only ERD](docs/HW8-ERD.pdf),
[shared wireframes](docs/HW8-Wireframes.pdf),
[HW8 agent wireframes](docs/HW8-AgentWireframes.pdf), and
[physical schema notes](docs/team-d/DESIGN.md#physical-schema-notes-separate-from-the-erd)
cover the integrated version. The diagrams describe the combined a-i implementation. Passwords are ciphered in per-user files;
SQLite stores account metadata and audit/content/message records.
See the [final checklist and teammate handoff](docs/team-d/DELIVERABLES.md)
for the remaining owner-specific documentation and carry-over questions.

## Homework 8: Team D features c and d

Administrators can choose **Add a brief** on a mission detail page, complete the
mission-scoped form, and save back to that mission. The brief, appended link and
both content/link audit events commit atomically. Terminal mission details offer
the same workflow. No existing assignments are replaced.

An authenticated user's unread message count appears on the next web page load
or terminal main menu after delivery. Only the matching recipient sees it;
opening a message clears its unread flag. No JavaScript is used.

See [current Team D HW8 design](docs/team-d/hw8/DESIGN.md) and
[verification/handoffs](docs/team-d/VERIFICATION.md). Team B's agent status/history, Team A's mission rules/status, and Team C's audit
filters/JSON downloads are integrated with portraits. The complete suite passes
618 tests and both method reports cover 564/564 methods (100%); see the
[verification](docs/team-d/VERIFICATION.md) for evidence and remaining personal checks.

## Agent portraits (HW8 i)

On an agent detail page, administrators choose **Upload or replace portrait**,
select a PNG/JPEG file, and save. All logged-in users can view the stored portrait.
Images are limited to 2 MiB, four million pixels, and 4096 pixels per side. Invalid
replacements preserve the previous image. Images are normalized to PNG and stored
as `data/portraits/<agent-id>.png`, outside SQLite; include that directory in backups.
The browser form uses ordinary multipart upload without JavaScript. Runtime
portraits are ignored by Git. See [portrait design](docs/team-d/hw8/portraits/DESIGN.md).
