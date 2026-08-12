# AttendGuard

A small command-line attendance eligibility tracker written in Kotlin.

Register your courses, mark each class as present / absent / cancelled, and the tool tells you
where you stand against the 75% attendance rule — including how many classes you can still afford
to skip, or how many you must attend in a row to recover.

Built as the system under test for a software testing and quality assurance exercise: the six
requirements below are managed in Kiwi TCMS, with manual test cases traced back to each one.

---

## Features

| Command | What it does |
|---|---|
| `add-course <CODE> <Name> [--threshold=75]` | Register a course |
| `list-courses` | List every registered course |
| `remove-course <CODE>` | Delete a course and its records |
| `mark <CODE> <yyyy-MM-dd> <P\|A\|C>` | Record one class |
| `status <CODE>` | Percentage, counts and eligibility for one course |
| `advise <CODE>` | How many classes you may skip, or must attend |
| `report` | Summary table across all courses |
| `export <file>` | Write the report as CSV |
| `help` / `exit` | Command list / save and quit |

Attendance is `present / (present + absent) * 100`. Cancelled classes never count as held.

**Eligibility bands** (default threshold 75%): `>= 75` ELIGIBLE, `70 – 74.99` AT_RISK,
`< 70` DEBARRED, no class held yet UNKNOWN.

---

## Build and run

Requires JDK 17 or newer.

```bash
gradle wrapper          # first time only, generates ./gradlew
./gradlew run           # start the interactive shell
./gradlew test          # run the automated test suite
./gradlew build         # compile + test
```

Data is stored in `attendance-data.csv` in the working directory. Pass a different path with
`./gradlew run --args="my-data.csv"`.

## Sample session

```
AttendGuard 1.0.0  |  data file: /home/you/attendguard/attendance-data.csv
Type 'help' for commands, 'exit' to quit.
> add-course CS101 Software Testing
OK: Added CS101 - Software Testing (threshold 75.00%)
> mark CS101 2026-08-01 P
OK: Marked CS101 on 2026-08-01 as PRESENT
> mark CS101 2026-08-02 A
OK: Marked CS101 on 2026-08-02 as ABSENT
> mark CS101 2026-08-03 C
OK: Marked CS101 on 2026-08-03 as CANCELLED
> status CS101
CS101 - Software Testing
Present   : 1
Absent    : 1
Cancelled : 1 (not counted)
Held      : 2
Attendance: 50.00%
Threshold : 75.00%
Status    : DEBARRED
> advise CS101
CS101: 50.00% (1/2) - DEBARRED
Attend the next 2 class(es) without a break to reach 75.00%.
```

---

## Requirements

| ID | Requirement |
|---|---|
| REQ-01 | Course management — register, list and remove courses |
| REQ-02 | Attendance marking — one entry per course per date |
| REQ-03 | Attendance percentage calculation |
| REQ-04 | Eligibility evaluation against the course threshold |
| REQ-05 | Skip / recovery advisor |
| REQ-06 | Persistence and CSV export |

Full acceptance criteria: [docs/REQUIREMENTS.md](docs/REQUIREMENTS.md).

## Project structure

```
src/main/kotlin/com/wickedsoni/attendguard/
├── Main.kt                     entry point, REPL loop
├── cli/CommandProcessor.kt     input line -> one deterministic output block
├── service/AttendanceService.kt validation and orchestration, returns Ok/Err
├── core/AttendanceCalculator.kt percentage arithmetic          (REQ-03)
├── core/EligibilityEvaluator.kt eligibility bands              (REQ-04)
├── core/BunkAdvisor.kt          skip / recovery arithmetic     (REQ-05)
├── data/CsvStore.kt             flat-file load and save        (REQ-06)
└── model/Models.kt              Course, Session, summary types
```

Pure logic lives in `core/` with no I/O, which is what makes the arithmetic requirements
directly unit-testable. `AttendanceService` never throws: every operation returns `Ok` or `Err`
with a user-facing message.

## Testing

16 JUnit 5 tests cover the arithmetic and validation rules, each named with the requirement it
verifies. They complement the manual test cases held in Kiwi TCMS rather than replacing them.

```bash
./gradlew test
```

## License

MIT
