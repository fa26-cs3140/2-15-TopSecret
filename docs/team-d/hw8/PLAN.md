# HW8 Team D: mission briefs and message indicators

Scope: c (create a brief from its mission) and d (new-message indicator in web
and terminal). Team B owns g/h; their status/history contracts are preserved.

## Week 1 design and prioritized backlog

1. Add an administrator-only mission brief form. Its URL identifies the mission;
   submitted fields cannot override the referring mission. Preserve entered data
   on validation failure, allow cancel, and return to the referring mission.
2. Append the generated brief ID to the mission junction without replacing any
   existing briefs or agents. Commit brief, junction, CREATE brief audit, and
   UPDATE mission audit together. Reject invalid/deleted missions and roll back
   all changes if a link or audit write fails.
3. Show an unread-message indicator at authenticated HTML render/menu boundaries.
   Read existing persistent read flags through the session-bound message service;
   never accept a recipient username from request data. Opening a message clears
   its unread state; sending, listing, and rendering a notice do not mark it read.
4. Refactor only the save transaction and shared notification-render boundary.
   Reuse existing forms, account/session authorization, and messaging stores.

## Acceptance tests

- Linked brief creation preserves mission assignments and literal multiline text.
- Anonymous/non-admin writes, missing mission, invalid date and forged mission ID.
- Forced audit/link failure rolls back content and preserves existing relations.
- Two logged-in recipients: only the intended recipient sees the new indicator.
- Delivery while logged in, next page/menu display, read/clear, multiple messages,
  restart persistence, and failures that cannot be displayed as successful delivery.
- Mockito unit boundaries plus separate real HTTP/SQLite integration tests.

## Week 2 completion checklist

Implement contracts, enable draft tests, add regression/adversarial cases, run the
full build/test and separate unit/integration reports, render current UML/ERD and
wireframes, and run the packaged app with disposable data. Document measured
coverage and any remaining teammate-owned stubs separately.
