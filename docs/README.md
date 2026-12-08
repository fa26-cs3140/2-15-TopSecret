# Documentation index

- [Current run instructions and web/terminal workflows](../README.md)
- [Whole-system class diagram PDF](HW8-ClassDiagram.pdf)
- [Shared screen wireframes PDF](HW8-Wireframes.pdf)
- [HW8 agent wireframes PDF](HW8-AgentWireframes.pdf), for agent status and mission history
- [Entity-only ERD PDF](HW8-ERD.pdf)
- [Current physical schema and model/session design](team-d/DESIGN.md)
- [Team D class diagram and related-data/session wireframes](team-d/README.md)
- [Final verification, grading checklist, and teammate handoff](team-d/DELIVERABLES.md)
- [Team B work plan and backlog](HW8-TeamB-WorkPlan.txt)
- [Shared model notes](data-models/DataModelOverview.txt)
- [Team roster with computing IDs and GitHub usernames](../teams.txt)

Team D HW8 c/d plan and workflows: [design](team-d/hw8/DESIGN.md).

The system class PDF is generated from compiled declarations plus reviewed
architecture relationships. The ERD intentionally omits column details; physical
columns and foreign keys are documented separately in DESIGN.md. Messaging and
persistent read indicators are implemented. Shared wireframes cover the
implemented login, records, mission-brief form,
message inbox/compose/detail and unread transition, audit log, and terminal flows.
Agent status/history wireframes describe the integrated g/h implementation.
The schema includes agent_mission_history and persisted agent status.
Account provisioning/first-login setup, administrator terminal editing and failure
states are documented in the shared README and wireframes. The current test
report records all resolved account and import/startup regressions.
Superseded documentation remains available in Git history.

- [Agent portraits: design, storage and current tests](team-d/hw8/portraits/DESIGN.md)
