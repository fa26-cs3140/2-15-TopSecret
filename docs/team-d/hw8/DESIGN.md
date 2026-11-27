# Team D HW8 design: c and d

## Class relationships

```mermaid
classDiagram
    PageHandler --> MissionBriefHandler
    MissionBriefHandler --> AppController
    AppController --> RecordEditor
    RecordEditor --> "RecordEditor.Store"
    SqliteRecordStore ..|> "RecordEditor.Store"
    PageHandler --> MessageWebHandler
    MessageWebHandler --> AuthenticatedMessageService
    AuthenticatedMessageService ..|> MessageService
    AuthenticatedMessageService --> MessageStore
    SqliteMessageStore ..|> MessageStore
    AgencyInterface --> MessageController
    MessageController --> MessageService
    HtmlPage ..> MessageWebHandler : rendered unread count
```

MissionBriefHandler serves GET/POST `/missions/{id}/briefs/new`. The referring
mission comes from the validated path, not a hidden field. AppController applies
existing administrator permissions and model validation. RecordEditor passes the
actor and UTC time to the transactional store. One transaction appends the brief
and junction link and writes CREATE/BRIEF and UPDATE/MISSION audit events.

## ERD boundary

```mermaid
erDiagram
    MISSIONS |o--o{ J_MISSION_BRIEFS : includes
    BRIEFS |o--o{ J_MISSION_BRIEFS : supports
    USERS ||--o{ AUDIT_LOG : acts
    USERS ||--o{ AGENT_MESSAGES : sends
    AGENTS ||--o{ AGENT_MESSAGES : receives
```

No new table is required by c/d. The mission junction is authoritative; the
legacy nullable briefs.mission_id field is not used as a second source of links.
Message read state remains in agent_messages. The indicator does not mark a
message read or reveal sender/body information. Recipient identity comes from
the authenticated message service, with no administrator inbox override.

## Wireframes

Mission detail (administrator): existing details and related links, Edit mission,
**Add a brief**. Following Add a brief opens an empty Title/Date/Text form headed
with the referring mission. Save returns to that mission; Cancel makes no write.
Invalid input retains the submitted values and shows the validation error.
Terminal mission detail offers the corresponding add-brief prompt.

Authenticated web pages: `New messages: N unread` with a link to My Messages.
The indicator is evaluated at the server-render boundary, so delivery after login
is visible on the next page load. Terminal main menu displays the same count with
option 10. An empty inbox has no indicator; an unavailable inbox is labelled
unavailable. Opening a message changes the count; displaying an indicator does not.
