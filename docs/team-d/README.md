# Team D: HW8 mission briefs, message indicators and agent portraits

Team D owns features c, d and i. The feature branch is
`team-d-hw8-agent-portraits`, based on NewDatabaseManagerRefactor
`d0e6725`. Team B owns g/h; its completed implementation and tests are integrated.

- [HW8 plan and backlog](hw8/PLAN.md)
- [HW8 c/d design and wireframes](hw8/DESIGN.md)

- [Current design, ERD, and wireframes](DESIGN.md)
- [Completed work and remaining team dependencies](WORK-PLAN.md)
- [Test results, coverage, and confirmed failure cases](VERIFICATION.md)
- [Grading checklist and teammate handoff](DELIVERABLES.md)
- [Team D UML PDF](TeamD-ClassDiagram.pdf)
- [Entity-only ERD PDF](TeamD-ERD.pdf)
- [Team D wireframe PDF](TeamD-Wireframes.pdf)
- [Shared team roster](../../teams.txt)

Team D: Vrisag Desinani; UVA computing ID `fae9xd`; GitHub `VrisagDesinani`.
The PDFs cover Team D's responsibilities and integration boundaries. They do not
replace the shared whole-system UML or Team C's messaging screen wireframes.

## Running the application

Build with `./gradlew build`, then run from the repository root.

```sh
java -jar build/libs/TopSecret.jar
java -jar build/libs/TopSecret.jar -web
java -jar build/libs/TopSecret.jar -web-admin
```

The default mode opens the authenticated terminal. `-web` starts the web
interface on port 3002 after accounts exist. `-web-admin` authenticates the
terminal user and starts the web server in the same process. The server stops
when that terminal exits. Accounts and passwords are managed through the
existing terminal workflow.

Terminal option 11 searches content text fields. Option 12 in `-web-admin`
lists current web sessions for administrators, including username, full token,
and last activity in UTC. Enter a token to revoke it, `r` to refresh the list,
or an empty line to return. The next request with a revoked token goes to
login. The list operation preserves the recorded last-activity times.

A valid web request refreshes the session's activity. Thirty minutes without
a request expires the token, including at the exact deadline. Each production
session lookup reloads current account permissions. A deleted account loses
access and a demoted administrator loses permission to edit. Session tokens
live in the web server process and are cleared on restart. Terminal admin checks
also reload current permissions. Cross-origin browser POSTs are rejected and
session cookies explicitly use SameSite=Lax; ordinary same-origin forms and
clients without browser origin metadata remain supported.

## HW8 mission-scoped brief creation

Administrators viewing a mission can choose **Add a brief**. The form at
`/missions/{id}/briefs/new` contains Title, Date and Text; it starts empty,
retains invalid submitted values, and offers Cancel. A successful POST returns
to the referring mission. The server trusts the path's mission ID, ignores
submitted mission identifiers, and validates current administrator permissions.
The terminal's mission detail offers the corresponding add-brief prompt.

The generated brief, its j_mission_briefs row, CREATE/BRIEF audit and
UPDATE/MISSION audit commit together. Existing brief and agent assignments are
preserved. An invalid/deleted mission or failed audit/link write rolls back all
new writes. The legacy briefs.mission_id field is not a second link source.
Mission reads now load assignments on one connection to avoid nested-reader
lock contention during concurrent brief additions.

## HW8 new-message indicators

Authenticated HTML pages display **New messages: N unread**, linking to My
Messages, when the recipient has unread messages. This includes record pages,
edit forms, and messaging pages. The terminal checks at each main-menu display
and points to option 10. Delivery after login is visible at the next render.
Rendering/listing an indicator does not mark messages read; opening a message
does. Counts survive restart because they use existing persisted read flags.

The session-bound messaging service supplies the count. No request parameter
chooses the recipient, and admins have no inbox override. Storage/identity
failures display notifications as unavailable rather than claiming an empty
inbox. There is no JavaScript or background browser polling. The server checks
read state at the page/menu render boundary.

## Record editing and audit

Team B's existing create/edit routes and form rendering call `AppController`.
Terminal content creation also calls that controller, refreshing the actor's
permissions immediately before saving.
It validates the complete submitted model and passes the authenticated actor
to `RecordEditor`. `SqliteRecordStore` writes all fields, mission junction
rows, and one CREATE or UPDATE audit row using one SQLite transaction.
SQL values use bound parameters and updates use the exact numeric record ID.
A failure rolls back both the content and audit writes. Missing update targets
create no audit entry. Multiline text and apostrophes persist literally.

Audit entries retain username, action, content type, content identifier, and
timestamp in UTC. Historical entries without offsets are preserved unchanged.
CREATE uses the generated record ID. Existing READ auditing is
preserved, and missing detail pages return 404 without a READ event.

## Relationships and search

Mission and assignment reads fail explicitly on storage errors, so an outage
cannot be presented as an empty edit form. The web server returns 503 and
preserves the saved assignments.

`RecordRelationships` supplies related records through the existing managers.
`RelatedRecordView` builds internal links from record types and IDs and escapes
the display labels.

- Facilities link to their country, agents, and missions.
- Countries link to their assigned facilities.
- Agents link to their facility and assigned missions.
- Missions link to their facility, briefs, and agents.
- Briefs link to assigned missions.

`RecordSearch` performs literal, case-insensitive substring matching across
brief title/date/text, agent name/birth/death/notes, facility name/abbreviation,
mission title, and country name. A record appears once even if several fields match. Empty
queries produce no matches. Search returns content references to the terminal.

Countries are seeded from Team A's supplied enum and can be created or renamed
through the existing web forms. The facility form requires a Country ID from
the Countries list. Related links connect countries and facilities, and terminal
search matches country names. Terminal option 13 opens Countries. Terminal facility creation accepts a
country name or numeric ID, and Exit cancels country selection.

Legacy facilities retain their IDs and other values during migration. The
three-argument Facility constructor and two-column sample TSVs remain compatible.
Their country is unassigned until a user selects one. Reinitialization preserves
edited country names and prevents duplicate seed rows.

## Existing accounts and messaging

Passwords remain in separate ciphered files (hex filenames for existing short
usernames; SHA-256 filenames for names over 112 characters). SQLite
stores username and admin metadata. Username and password rules are enforced
by the existing account manager. Tests verify separate passwords, password
replacement, and the account-table columns.

Terminal option 9 sends a message and option 10 opens the current user's inbox.
Team C's Homework 7 web messaging center and read indicators are integrated.
The shared navigation opens `/messages`; Team C maintains its inbox, compose,
and message-detail behavior. The same session manager authenticates messaging
and record requests. The content edit/search services operate on agency records.
New account provisioning rejects case-equivalent usernames at both service and
SQLite insertion boundaries. Existing legacy ambiguous accounts still fail
closed in messaging; the recipient privacy guard is preserved.

## Tests and remaining work

Run `./gradlew test build unitTest integrationTest jacocoTestReport jacocoUnitTestReport`.
See VERIFICATION.md for measured results: 651 passing tests, zero skips/failures,
and 568/568 methods covered in both complete-suite and unit reports. Features
 a/b/e/f/g/h are integrated with c/d/i. Each teammate must run a personal system
test, and the merged submission commit should be retested. Method coverage is
not a guarantee that every possible bug has been found.

## Agent portraits (HW8 i)

Administrators upload PNG/JPEG portraits from an agent detail page. Images are
validated, normalized to PNG and atomically stored under data/portraits by agent
ID. Authenticated users can view them. No database column or JavaScript is added.
See [design](hw8/portraits/DESIGN.md) and [current verification](hw8/portraits/VERIFICATION.md).

Administrator provisioning stores only a username; the owner chooses a password
at their first terminal login, before web login becomes available. Existing
passwords cannot be reset through first-login setup. See the shared README for
current account, atomic file publication, terminal editing and startup details.
