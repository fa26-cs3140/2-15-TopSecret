# HW8 integrated verification

Verified source `a905fb9`, including shared NewDatabaseManagerRefactor `d0e6725`.
Team D implements c/d/i; the combined source also includes a/b/e/f/g/h.
The portrait branch must be merged and the submission branch retested before
these results describe that branch.

```sh
./gradlew test build unitTest integrationTest jacocoTestReport jacocoUnitTestReport
```

| Check | Measured result |
| --- | --- |
| Complete suite | 651 passed; zero failures, errors or skips |
| Separate unit task | 508 passed; zero failures, errors or skips |
| Separate integration task | 143 passed; zero failures, errors or skips |
| Build and executable JAR | Passed |
| Complete-suite method coverage | 568/568 = 100% |
| Unit-task method coverage | 568/568 = 100% |

The separate tasks partition the complete suite; their counts are not additional
tests. No production classes/methods were excluded from coverage, and no tests
were disabled or reclassified to obtain these results. Method coverage measures
execution of methods, including constructors/accessors; it does not prove that
all branches or every possible failure are covered.

## Automated regression checks

- c: mission-path-derived brief creation, forged mission field ignored, permission
  checks, retained validation values, atomic brief/link/two audit writes, audit
  failure rollback, retained assignments and concurrent appends.
- d: recipient-only notices on the next HTML render/terminal menu, delivery after
  login, listing does not mark read, authorized opening clears count, restart
  persistence and no administrator inbox override.
- i: parser/storage/mocked HTTP plus real HTTP/SQLite/disk tests; see the
  [portrait verification](hw8/portraits/VERIFICATION.md).
- Shared regressions: legacy missions acquire rule/activity defaults without
  losing records; inactive missions reject assignments and keep briefs; direct
  mission/agent inactivation removes current assignments and preserves history.
  Reinitialization reconciles old inactive/dead assignments. Human-readable
  rule/status selectors retain stable posted values. Constructor, setter,
  role-delegation and audit-filter tests close previously uncovered methods.

## Packaged application and adversarial checks

The executable JAR ran with disposable data through actual terminal bootstrap,
admin/user login and HTTP sessions. Checks passed mission/agent creation,
readable selectors, linked brief creation, persisted audit entries, standard-user
write denial, recipient-only message notices and read/clear. A terminal logged in
before web delivery displayed the notice on its next main menu.

Stress checks passed 64 concurrent brief appends with 10 KB bodies and literal
SQL/HTML payloads, retaining every link, original assignment and expected audit;
40 concurrent message deliveries yielded the exact recipient count. Combined
g/h and c/d checks retained past mission history after inactivation, and brief
creation on inactive missions remained available. Audit user filters, ascending/
descending sort, literal injection strings, invalid sort rejection, authenticated
JSON download and exclusion of unrelated briefs passed. Portrait stress passed
64 concurrent replacements with complete PNG validation and restart persistence.
Deterministic malformed-input checks exercised 1,000 mutated images and 3,000
multipart bodies without unexpected runtime failures.

Gradle XML/HTML and JaCoCo reports are under build/reports. Disposable harnesses,
logs and runtime images are outside tracked source. The build currently emits
Gradle deprecation and SQLite native-access warnings; these did not fail checks.

## Remaining submission checks

Each member must personally run a system test and complete the course check-in.
One agent's test run cannot satisfy that personal requirement for all members.
After PR merge, rerun the command on the exact submission commit. No additional HW8 feature blocker was observed in the exercised workflows.
The final review also fixed and regression-tested three additional findings:

- Country-name lookup prefers a unique exact match and accepts partial names only
  when unambiguous. The packaged app now maps Sudan to Sudan and Guinea to Guinea.
- The terminal reports a failed mission-status update rather than printing success.
- Invalid submitted mission-status values are rejected before any persistence.

## Account and terminal regression closure

The supplied HW5 account rule is confirmed and implemented: administrators add
only usernames, and associated users initialize passwords at first terminal
login. Later instructions keep account management in the terminal. Standard
users cannot see or invoke provisioning; permissions are reloaded after input.
Uppercase usernames are accepted, with case-equivalent duplicate protection.
Existing short-name credential paths/mapping direction remain compatible.

ProgramControlAuthenticationTest and FirstLoginAccountIntegrationTest cover
bootstrap, pending/existing/unknown/deleted users, invalid passwords, cancellation,
storage failures, owner setup and authenticated web access after setup. Browser
POSTs cannot initialize a password. Tests also cover literal password spaces,
independent passwords, old-password invalidation, long valid usernames, unchanged
key bytes, metadata-only SQLite schema and absence of password bytes in SQLite.

Two simultaneous initial setups publish exactly one password. Concurrent
bootstrap attempts create only one administrator and preserve its credential.
Failed writes cannot truncate or delete existing credentials. FileHandler's
atomic publication is tested separately; the complete file is written before
publication, with temporary files cleaned. No coverage exclusion was added.

Terminal role changes now report failed writes without mutating the account or
emitting a success audit. Terminal storage outages end with an explicit message.
Record editing is available to administrators using the existing controller:
blank retains values, /clear empties, /cancel cancels. Tests verify saved fields,
UPDATE audit, audit-failure rollback and demotion during input preventing a save.
Legacy TSV imports reject blank paths and preserve filenames when stripping a
trailing separator. The merged inactive-mission read-only form is also tested.

The packaged JAR was rerun with the corrected provisioning/first-login flow and
all HW8 stress checks. Additional account checks exercise initial-write I/O
failure/retry, wrong-password denial without reset, literal-password changes,
standard-user provisioning denial and audited terminal editing. Help works
without data/accounts; missing or malformed keys produce clear errors without
stack traces or silently replacing keys. The existing multi-mapping key-book
format and account mapping direction are retained.

No previously reported account-flow requirement question remains unresolved.

The review cannot guarantee that no other bug exists or promise a grade.
