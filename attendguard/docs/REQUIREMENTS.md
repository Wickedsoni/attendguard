# AttendGuard — Requirements Specification (v1.0)

Six functional requirements. Each one is the unit of traceability used in Kiwi TCMS:
one child Test Plan per requirement, and every test case tagged with the requirement ID.

---

## REQ-01 — Course Management
The system shall let the user register, list and remove courses.

**Acceptance criteria**
1. A course is identified by a code of 4–8 alphanumeric characters, normalised to upper case.
2. A course name must be non-empty.
3. An attendance threshold may be supplied; the default is 75.0 and the valid range is `0 < t <= 100`.
4. A duplicate course code is rejected and the existing course is left unchanged.
5. Removing a course also removes every attendance record belonging to it.

## REQ-02 — Attendance Marking
The system shall record one attendance entry per course per date.

**Acceptance criteria**
1. An entry has a status of PRESENT (`P`), ABSENT (`A`) or CANCELLED (`C`).
2. Dates are accepted only in `yyyy-MM-dd` format; any other input is rejected.
3. A date later than the current system date is rejected.
4. A second entry for the same course and date is rejected.
5. Marking against an unregistered course code is rejected.

## REQ-03 — Attendance Percentage Calculation
The system shall compute attendance as `present / held * 100`.

**Acceptance criteria**
1. Classes held = PRESENT + ABSENT. CANCELLED classes are excluded from the denominator.
2. The result is rounded to two decimal places using HALF_UP.
3. When no class has been held the percentage is reported as `N/A`, not `0.00%`.
4. The `report` command's overall percentage equals total present / total held across all courses.
5. The displayed counts always satisfy `present + absent = held`.

## REQ-04 — Eligibility Evaluation
The system shall classify each course against its threshold.

**Acceptance criteria**
1. `percentage >= threshold` → **ELIGIBLE**.
2. `threshold - 5 <= percentage < threshold` → **AT_RISK**.
3. `percentage < threshold - 5` → **DEBARRED**.
4. No class held → **UNKNOWN**.
5. A course with a custom threshold is evaluated against that threshold, not the default 75.

## REQ-05 — Skip / Recovery Advisor
The system shall tell the user how many classes may be skipped, or must be attended.

**Acceptance criteria**
1. When eligible, the advisor reports the largest `k` such that `present * 100 >= threshold * (held + k)`.
2. When `k = 0`, the message states that no class can be skipped.
3. When not eligible, the advisor reports the smallest `n` such that `(present + n) * 100 >= threshold * (held + n)`.
4. When no class has been held, the advisor reports that no advice is available.
5. When the threshold is 100% and a class was missed, the advisor reports the situation as unrecoverable.

## REQ-06 — Persistence and Export
The system shall retain data between runs and export a report.

**Acceptance criteria**
1. Every mutating command writes the data file immediately.
2. On start-up the data file is loaded, so courses and records survive a restart.
3. A corrupt line in the data file is skipped with a warning; the application still starts.
4. `export <path>` writes a CSV with a header row plus one row per course.
5. The export path's parent directories are created when they do not exist.
