# Agent portraits: HW8 i design and acceptance contract

`PageHandler` uses `AgentPortraitHandler`, which authorizes with the existing
session/administrator boundary and verifies the agent through `AppController`.
`PortraitUpload` parses one bounded multipart file. `AgentPortraitStore` validates
and stores it. `WebServer` supplies a disk store; tests inject a temporary store.
Existing constructors and all teammate mission/messaging behavior are retained.

```mermaid
classDiagram
    WebServer --> PageHandler
    PageHandler --> AgentPortraitHandler
    AgentPortraitHandler --> AppController : existing agent and permissions
    AgentPortraitHandler ..> PortraitUpload : bounded multipart bytes
    AgentPortraitHandler --> AgentPortraitStore
    AgentPortraitStore ..> ImageIO : validates and reencodes PNG
```

## Disk association and ERD

There is no portrait table, BLOB, or column. `data/portraits/<positive-agent-id>.png`
uses the existing AGENTS identifier. Missing images are normal. Upload files are
ignored by Git. The current eleven-table ERD is unchanged by this feature.

## Web workflow

- Agent detail displays its portrait if present and an **Upload or replace
  portrait** link for administrators. Standard authenticated viewers see the
  image without edit controls.
- GET `/agents/{id}/portrait/edit`: multipart file form, Save and Cancel. The
  existing unread-message indicator remains available; no JavaScript is used.
- POST `/agents/{id}/portrait`: one file named `portrait`; success redirects to
  the agent detail. Authentication is required and only admins may upload.
- GET `/agents/{id}/portrait`: authenticated image response, `image/png`,
  `nosniff`, `no-store`. Missing agent/file is 404. Unsupported methods are 405.
- Invalid upload redisplays the form with 400. Disk failures return 503 without
  replacing the old image. Anonymous requests redirect to login; denied writes
  return 403 before reading the upload body.

## Validation and replacement

At most 2 MiB of uploaded image bytes; multipart parsing permits an additional
16 KiB of framing and at most 8 KiB of headers. Exactly one portrait file is
accepted. Filenames, path fragments and claimed MIME types never choose a disk
path or determine the decoded format. PNG and JPEG are checked by ImageIO,
limited to 4096 pixels per side and four million total pixels before decoding,
and re-encoded to PNG (metadata and trailing content are not copied).

A temporary file in the portrait directory is atomically renamed over the target
only after validation/encoding. Concurrent saves are last-writer-wins, and readers
see a complete old or new image. Temporary files are cleaned after failures.
The filesystem must support same-directory atomic moves; otherwise saving fails
safely. Uploading a file is separate from editing an agent's database fields;
this implementation adds no portrait-specific audit-table writes. Ordinary agent
record views retain the existing READ audit behavior.

## Limits

There is no portrait removal UI or orphan-file garbage collection. A missing
agent is never served even if its old image remains on disk. Back up the portrait
directory alongside SQLite and ciphered credentials. Shared mission safety and migration regressions are verified alongside feature i;
see VERIFICATION.md for measured results.
