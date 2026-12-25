# ToolTrack requirements and test coverage

How I wrote the requirements for this portfolio project: each one as a user story with acceptance criteria an
analyst or QA tester can check, and the automated tests that prove it. The names in the last column are the
JUnit, PHPUnit, pytest or smoke test names, so a reviewer can find each one.

## Roles

| Role | Who | Can change data |
|---|---|---|
| Technician | Works on tools at a base | Yes, except approvals, cancellations and certification sign-off |
| Base supervisor | Runs a base | Yes, everything |
| Viewer | Planning, finance or an auditor | No |

## Tools and certificates

| ID | Story | Acceptance criteria | Tests |
|---|---|---|---|
| T1 | As a technician, I want to send an available tool to a rig, so the fleet view stays true. | Tool becomes "On job" at the rig; history line with my name. Refused (409 or red box) if the certificate has expired, work is open, or a transfer is pending or approved. | `ToolServiceTest.dispatch*`, `anApprovedTransferStillBlocksDispatch`, `PageControllerTest.actionsAreRecordedUnderTheSignedInName`, smoke "Dispatch of a tool with an expired certificate is 409" |
| T2 | As a technician, I want a returned tool to get an inspection automatically, so nothing goes back offshore uninspected. | Return puts the tool in maintenance and opens a post-job inspection due in 3 days. | `ToolServiceTest.returningFromAJobOpensAPostJobInspection`, smoke "Returning it opens a post-job inspection" |
| T3 | As a supervisor, I want to sign off certifications, so only an authorised person renews a certificate. | Done on a certification renews the certificate for 12 months; a technician is refused and the certificate is unchanged. | `WorkOrderServiceTest.onlyASupervisorCanSignOffACertification`, `finishingACertificationRenewsTheCertificateAndReleasesTheTool` |
| T4 | As the operations team, we want new equipment added from the supplier's list without retyping it. | CSV checked row by row (serial format, duplicates in the file and in ToolTrack, base code, dates); valid rows created through the API; failures written to an error file; `--dry-run` sends nothing. | `test_import_tools.py` (6 tests), `ToolServiceTest.createRejects*`, `ApiControllerTest.createToolReturns201OrFieldErrors`, CI step "Python scripts work against the container" |

## Transfers between bases

| ID | Story | Acceptance criteria | Tests |
|---|---|---|---|
| X1 | As a technician, I want to request a transfer, so a tool can move to the base that needs it. | Only available tools; destination differs from the current base; ETA not in the past; request recorded in my name. | `transferToTheSameBaseOrInThePastIsRejected`, `onlyAvailableToolsCanBeTransferred` |
| X2 | As a supervisor, I want to approve transfers, so two people have seen every move before the tool leaves. | Requested → Approved → Shipped → Received. Shipping before approval is refused. The requester can't approve their own request. Technicians and viewers can't approve (403). Approver's name and time shown. | `aTransferCanNotShipBeforeASupervisorApprovesIt`, `theRequesterCanNotApproveTheirOwnTransfer`, `aTechnicianCanNotApproveOrCancel`, `PageControllerTest.aSupervisorApprovesAndTheirNameIsRecorded`, `ApiControllerTest.transferRequestApproveThenShip`, smoke "The requester can't approve their own transfer (409)" |
| X3 | As a supervisor, I want to cancel a transfer until it ships. | Requested or approved can be cancelled by a supervisor; shipped can't. | `aShippedTransferCanNotBeCancelled`, `cancellingARequestLeavesTheToolWhereItIs` |

## Sign-in and access

| ID | Story | Acceptance criteria | Tests |
|---|---|---|---|
| A1 | As anyone, I must sign in before seeing data. | Pages redirect to the login page and return to the page asked for afterwards. `/health` and the read API stay open. | `PageControllerTest.withoutSigningInAPageGoesToTheLoginPageAndComesBack`, smoke "A page without signing in goes to login" |
| A2 | As a security reviewer, I want passwords and sessions handled safely. | PBKDF2 hashes only; signed cookie; an edited cookie or another secret is refused; role read from the database, not the cookie. | `SecurityTest` (6 tests), `anEditedSignInCookieIsTreatedAsSignedOut`, `theRoleComesFromTheDatabaseNotTheCookie` |
| A3 | As a supervisor, I want password-guessing stopped and visible. | 5 wrong passwords lock the account for 15 minutes; the same message for an unknown user and a wrong password; every attempt logged; a supervisor can unlock. | `AuthServiceTest` (7 tests), `PageControllerTest.supervisorsCanUnlockAnAccount` |
| A4 | As a viewer, I can read everything but change nothing. | Change buttons hidden; the server answers 403 to any change. | `aViewerCanReadButNotChange`, smoke "A viewer can't change data (403)" |

## Audit and reporting

| ID | Story | Acceptance criteria | Tests |
|---|---|---|---|
| R1 | As an auditor, I want to see who did what and when. | Activity log filtered by person, type and dates; written in the same transaction as each change; CSV export that opens safely in Excel. | `activityFiltersByPersonTypeAndDate`, `activityCsvIsExcelSafe`, `activityPageShowsFilterErrorsInsteadOfFailing` |
| R2 | As a base supervisor, I want a morning list of certificates to renew. | Python reminder groups due and expired certificates by base, writes a CSV, exits 2 if a certificate expired on a rig; runs every morning in GitHub Actions. | `test_cert_reminder.py` (6 tests), workflow `cert-reminder.yml` |
| R3 | As a supervisor, I want to plan recertification work in one go. | PHP planner lists tools due within 45 days, at a base, without a planned certification; a supervisor creates one work order per ticked tool through the API; others see it read-only; form checks and CSRF. | `RecertPlannerTest` (6 tests), `SessionTest` (3 tests), CI step "PHP pages answer" |
| R4 | As operations, we want printable documents. | Transfer note and readiness report as PDFs. | `DashboardAndReportTest`, smoke "Readiness report is a PDF" |
