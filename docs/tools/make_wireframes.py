"""Render the current implemented HW8 screens with ReportLab, from the repo root.

Run: python docs/tools/make_wireframes.py
Agent status/history detail screens also appear in Team B's wireframes.
"""
from pathlib import Path
import textwrap

from reportlab.lib import colors
from reportlab.lib.pagesizes import landscape, letter
from reportlab.pdfgen import canvas


OUTPUT = Path(__file__).resolve().parents[1] / "HW8-Wireframes.pdf"
WIDTH, HEIGHT = landscape(letter)
INK = colors.HexColor("#17334a")
SCREENS = [
    ("Login | /login", ["Username: [________________]", "Password: [****************]", "[Log in]", "Invalid login: error above the login form.", "Anonymous protected requests redirect here."], "No navigation or unread notice before authentication."),
    ("Main menu | /menu", ["Logged in as ghost", "[Briefs] [Agents] [Facilities] [Missions]", "[Countries] [Messages]", "[Review audit log] (administrator only)", "New messages: 2 unread -> /messages"], "Shared authenticated navigation includes Log out."),
    ("Record list | /briefs", ["Briefs", "[New brief] (administrator only)", "[1. Operation Sandtrap]", "[2. Recon notes]", "Other lists: agents, facilities, missions, countries."], "Each record links to its detail page; new links open forms."),
    ("Record detail | /agents/1", ["Name: Ghost; birth/death dates; notes", "Facility ID: 2; Status: Active", "Mission history: Recon (current), Sandtrap (past)", "Related: [facility: Headquarters] [mission: Recon]", "[Edit agent] (administrator only)"], "Inactive/Dead removes current assignments and keeps history. Portraits pending."),
    ("Mission detail | /missions/1", ["Title: Recon", "Brief IDs: [1, 2]; Agent IDs: [1]", "Facility ID: 2", "Related: [facility] [briefs] [agents]", "[Edit mission] [Add a brief] (admin only)"], "Add a brief opens /missions/1/briefs/new. Existing links stay."),
    ("Add mission brief | /missions/1/briefs/new", ["New brief for mission 1.", "Title: [________________________]", "Date: [yyyy-mm-dd]", "Text: [multiline body________________]", "[Save] [Cancel -> /missions/1]"], "Save links atomically and redirects to mission 1; error retains fields."),
    ("Create/edit record | /{type}/{id}/edit", ["Record-specific labelled fields", "Brief: title, date, text", "Agent: name, dates, notes, facility ID, status dropdown", "Mission: title, facility ID, brief IDs, agent IDs", "[Save] [Cancel]"], "Administrator only. Invalid input shows an alert and retains values."),
    ("Country/facility detail", ["Country: Canada", "Related records: [facility: Headquarters]", "[Edit country] (administrator only)", "Facility: Headquarters (HQ)", "Related: [country: Canada] [agents] [missions]"], "Facility form requires a persisted Country ID; labels follow renames."),
    ("Inbox | /messages", ["My Messages", "[Compose Message]", "[From: sender | Unread | Sent: timestamp]", "[From: colleague | Read | Sent: timestamp]", "New messages: 1 unread -> inbox"], "Listing and notice rendering do not mark a message read."),
    ("Compose | /messages/new", ["Recipient agent: [Ghost v]", "Message: [multiline body_______________]", "[Send Message]", "[Back to inbox]", "Validation errors retain entered body/recipient."], "Recipient is selected by agent ID; no administrator inbox override."),
    ("Message detail | /messages/{id}", ["Read Message", "From: sender", "To: Ghost; Sent: timestamp", "Message body (escaped text)", "[Back to inbox]"], "Authorized opening marks read and clears/decrements the next notice."),
    ("Audit log | /audit", ["Audit Log (administrator only)", "timestamp | username | action | type | identifier", "2026-12-04...Z | admin | CREATE | BRIEF | 2", "2026-12-04...Z | admin | UPDATE | MISSION | 1", "Existing log output; user/date controls are not implemented."], "HW8 e owner must add filtering/sorting; this is the current branch."),
    ("Terminal | authenticated main menu", ["New messages: 2 unread (option 10).", "9 Send an agent message; 10 My messages", "11 Search; 13 Countries", "12 Web sessions (admin in -web-admin mode)", "0 Exit"], "Delivery while logged in appears on the next main-menu display."),
    ("Terminal | mission detail", ["Mission: Recon; related IDs/details", "1 Add a brief to this mission; 0 Back (admin)", "Title: ...; Date: yyyy-mm-dd; Text: ...", "Added brief 2 to mission 1.", "Validation failures report error without partial writes."], "The terminal uses the same controller and atomic store as the web."),
    ("Terminal | search and sessions", ["Search query: Recon -> matching record references", "Administrator session list in -web-admin:", "username | token | last activity", "Token to revoke; r refresh; empty line return", "Revoked/expired cookie -> login on next request."], "Sessions are process-local; 30-minute sliding inactivity expiry."),
    ("Notice and permission states", ["Unread count > 0: linked New messages notice", "Unread count = 0: no notice", "Unavailable inbox: notifications temporarily unavailable", "Non-admin brief form -> 403; missing mission -> 404", "Unsupported brief form method -> 405"], "No JavaScript or browser polling. Refresh/menu checks persisted state."),
]


def render():
    pdf = canvas.Canvas(str(OUTPUT), pagesize=(WIDTH, HEIGHT))
    pdf.setTitle("Top Secret HW8 implemented screen wireframes")
    for page in range(4):
        pdf.setFillColor(INK)
        pdf.setFont("Helvetica-Bold", 18)
        pdf.drawString(30, HEIGHT - 35, "Top Secret - HW8 Screen Wireframes")
        pdf.setFont("Helvetica", 9)
        pdf.drawString(30, HEIGHT - 53, "Implemented: Team D c/d and Team B g/h. Remaining a/b/e/f/i features are owner handoffs.")
        for index, (title, lines, note) in enumerate(SCREENS[page * 4:page * 4 + 4]):
            x = 30 + (index % 2) * 375
            y = 55 + (1 - index // 2) * 245
            pdf.setFillColor(colors.HexColor("#eef3f7"))
            pdf.setStrokeColor(INK)
            pdf.rect(x, y, 357, 220, fill=1)
            pdf.setFillColor(INK)
            pdf.setFont("Helvetica-Bold", 10)
            pdf.drawString(x + 12, y + 200, title)
            pdf.setFont("Helvetica", 9)
            cursor = y + 178
            for line in lines:
                for wrapped in textwrap.wrap(line, width=66):
                    pdf.drawString(x + 12, cursor, wrapped)
                    cursor -= 13
                cursor -= 5
            pdf.setFont("Helvetica-Oblique", 8)
            for i, line in enumerate(textwrap.wrap(note, width=78)):
                pdf.drawString(x + 12, y + 29 - 11 * i, line)
        pdf.setFont("Helvetica", 8)
        pdf.drawString(30, 25, "Current code snapshot 0ec8fa5 | 2026-12-07 | Layouts specify behavior, not exact CSS.")
        pdf.drawRightString(WIDTH - 30, 25, f"{page + 1} / 4")
        pdf.showPage()
    pdf.save()


if __name__ == "__main__":
    render()
