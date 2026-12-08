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
    ("Record detail | /agents/1", ["Name: Ghost; birth/death dates; notes", "Facility ID: 2; Status: Active", "Mission history: Recon (current), Sandtrap (past)", "Related: [facility: Headquarters] [mission: Recon]", "[Edit agent] (administrator only)"], "Inactive/Dead removes current assignments and keeps history. [Portrait image] and admin [Upload or replace portrait] link."),
    ("Mission detail | /missions/1", ["Title: Recon", "Brief IDs: [1, 2]; Agent IDs: [1]", "Facility: 2; Moscow Rules; Active", "Related: [facility] [briefs] [agents]", "[Edit mission] [Add a brief] (admin only); [Download JSON]"], "Add a brief opens /missions/1/briefs/new. Existing links stay."),
    ("Add mission brief | /missions/1/briefs/new", ["New brief for mission 1.", "Title: [________________________]", "Date: [yyyy-mm-dd]", "Text: [multiline body________________]", "[Save] [Cancel -> /missions/1]"], "Save links atomically and redirects to mission 1; error retains fields."),
    ("Create/edit record | /{type}/{id}/edit", ["Record-specific labelled fields", "Brief: title, date, text", "Agent: name, dates, notes, facility ID, status dropdown", "Mission: title, facility/brief/agent IDs; rules/status dropdowns", "[Save] [Cancel]"], "Rules: Moscow/London Rules. Status: Active/Inactive. Errors retain fields."),
    ("Country/facility detail", ["Country: Canada", "Related records: [facility: Headquarters]", "[Edit country] (administrator only)", "Facility: Headquarters (HQ)", "Related: [country: Canada] [agents] [missions]"], "Facility form requires a persisted Country ID; labels follow renames."),
    ("Inbox | /messages", ["My Messages", "[Compose Message]", "[From: sender | Unread | Sent: timestamp]", "[From: colleague | Read | Sent: timestamp]", "New messages: 1 unread -> inbox"], "Listing and notice rendering do not mark a message read."),
    ("Compose | /messages/new", ["Recipient agent: [Ghost v]", "Message: [multiline body_______________]", "[Send Message]", "[Back to inbox]", "Validation errors retain entered body/recipient."], "Recipient is selected by agent ID; no administrator inbox override."),
    ("Message detail | /messages/{id}", ["Read Message", "From: sender", "To: Ghost; Sent: timestamp", "Message body (escaped text)", "[Back to inbox]"], "Authorized opening marks read and clears/decrements the next notice."),
    ("Audit log | /audit", ["Audit Log (administrator only)", "timestamp | username | action | type | identifier", "2026-12-04...Z | admin | CREATE | BRIEF | 2", "2026-12-04...Z | admin | UPDATE | MISSION | 1", "User: [username] Sort: [Ascending / Descending] [Apply]"], "Filters use an authenticated administrator request; invalid sort returns 400."),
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
        pdf.drawString(30, HEIGHT - 53, "Implemented HW8 a-i: mission rules/status, briefs, notices, audit filters, JSON, agent status/history and portraits.")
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
        pdf.drawString(30, 25, "Verified source a905fb9 | 2026-12-08 | Layouts specify behavior, not exact CSS.")
        pdf.drawRightString(WIDTH - 30, 25, f"{page + 1} / 6")
        pdf.showPage()
    pdf.setFillColor(INK)
    pdf.setFont("Helvetica-Bold", 18)
    pdf.drawString(30, HEIGHT - 35, "Top Secret - Agent Portrait Workflow")
    pdf.setFont("Helvetica", 12)
    lines = ["Agent detail: portrait image and administrator Upload or replace portrait link.",
             "GET /agents/{id}/portrait/edit: Choose file (PNG/JPEG), Save portrait, Cancel.",
             "POST /agents/{id}/portrait: multipart file upload; success redirects to agent detail.",
             "GET /agents/{id}/portrait: authenticated image/png response; no script.",
             "Invalid image: error form and old portrait preserved; disk unavailable: 503.",
             "Anonymous: login redirect. Non-admin upload: 403. Missing agent/file: 404.",
             "2 MiB / 4 million pixels / 4096 pixels per side; disk filename is the agent ID."]
    for i, line in enumerate(lines):
        pdf.drawString(30, HEIGHT - 90 - i * 35, line)
    pdf.setFont("Helvetica", 8)
    pdf.drawRightString(WIDTH - 30, 25, "5 / 6")
    pdf.showPage()
    pdf.setFillColor(INK)
    pdf.setFont("Helvetica-Bold", 18)
    pdf.drawString(30, HEIGHT - 35, "Top Secret - Account Setup and Terminal Editing")
    pdf.setFont("Helvetica", 11)
    workflow = [
        "Administrator: main menu 5 Create User -> Username only -> standard account provisioned.",
        "No password field is shown or stored during account provisioning.",
        "Owner's first terminal login: Username -> choose valid Password -> authenticated menu.",
        "Invalid initial passwords reprompt; failed storage reports an error and allows retry/cancel.",
        "Existing login: Username -> current Password. Wrong credentials never reset a password.",
        "Change Password: verify current password -> new valid password. Old password stops working.",
        "Web login: new accounts must finish password setup in the terminal; no account management.",
        "Usernames: 3+ letters/digits/hyphens/underscores; no case-equivalent duplicates.",
        "Passwords: 5+ characters with uppercase/lowercase letters; literal spaces retained.",
        "Terminal record type menu: 5 Edit (administrator only) -> existing record ID.",
        "Each current value is shown. Blank keeps; /clear empties; /cancel discards the edit.",
        "Selectors show available values/labels. Save validates and refreshes actor permissions.",
        "Success: Record updated. Failure: error and no partial content/audit writes.",
        "Standard users cannot see or execute Create User/Edit/Manage User Permissions.",
    ]
    cursor = HEIGHT - 80
    for line in workflow:
        for wrapped in textwrap.wrap(line, width=109):
            pdf.drawString(30, cursor, wrapped)
            cursor -= 17
        cursor -= 9
    assert cursor > 35, "Account workflow page overflow"
    pdf.setFont("Helvetica", 8)
    pdf.drawString(30, 25, "Verified source a905fb9 | Passwords remain ciphered files; no JavaScript.")
    pdf.drawRightString(WIDTH - 30, 25, "6 / 6")
    pdf.showPage()
    pdf.save()


if __name__ == "__main__":
    render()
