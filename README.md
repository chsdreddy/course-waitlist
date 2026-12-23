# Course Waitlist (CLI)

Enrollment, drop and FIFO waitlist promotion for one Java course with **30 seats**.
A learner needs **70% or higher** in 12th standard / Intermediate. Data is held in memory.

## Setup
JDK 17 or later and Maven 3.6.3 or later.

## Build, test, run
```bash
mvn clean verify
java -jar target/course-waitlist.jar data/verified-marks.csv
```
Demo (fills 30 seats, queues 2, drops 1):
```bash
java -jar target/course-waitlist.jar data/verified-marks.csv < data/demo-commands.txt
# Windows PowerShell:
Get-Content data\demo-commands.txt | java -jar target\course-waitlist.jar data\verified-marks.csv
```

### Without Maven (macOS / Linux)
Put `junit-platform-console-standalone` (1.9 or later) in the project folder and set `J` to its file name.
```bash
J=junit-platform-console-standalone-1.10.1.jar
javac --release 17 -d out/main $(find src/main -name '*.java')
javac --release 17 -d out/test -cp out/main:$J $(find src/test -name '*.java')
java -jar $J execute -cp out/main:out/test --scan-classpath
java -cp out/main com.coursewaitlist.cli.Main data/verified-marks.csv
```

## Verified marks file
One `learnerId,percentage` row per learner, UTF-8, optional header, no quotes.
Any bad row or repeated id stops start-up and names the line. The supplied data is **made up**.

## Commands
| Command | Effect |
|---|---|
| `enroll <id>` | Enroll, or join the waitlist when all 30 seats are taken |
| `drop <id>` | Free a seat (left or completed the course), or leave the waitlist |
| `status` | Show seats and waitlist |
| `help`, `exit` | Help, quit |

## Logs
Every outcome and promotion is logged to standard error. To keep them in a file, add `2> audit.log`
(start-up errors go there too).

## Limitations (accepted for this scope)
- No login: anyone at the terminal can drop a learner, or enroll using another learner's id.
- The marks file is trusted as it is; protect who can edit it.
- One person with two ids in the file is treated as two learners.
- No persistence; run one instance only.
- Promoted learners are logged, not otherwise notified.
- Race tests cannot prove thread safety.
