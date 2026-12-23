# AI Prompt and Use Record

**Assistant:** Claude (Claude Sonnet 5.5), used on 21 December 2026 to design, code, test and document.
**No credentials or personal data** were included in the prompts below (the attached assessment PDF carries the candidate's name).

## Prompts (verbatim)
**Prompt 1**
> Act as a Senior Java Developer with more than 20 years of experience designing applications, writing JUnit test cases, and using AI. Review the attached file and desgin the requirement.
> 1. Do not helluscinate.Ask me questions if required.

Response: no content recorded.

**Prompt 2** (with the assessment PDF)
> Act as a Senior Java Developer with 20+ years of experience designing applications, writing JUnit test cases, and using AI. Review the attached file and design the requirements.
> 1. Do not hallucinate or assume if you are not sure about the response.
> 2. Never hesitate to ask any questions to clarify your queries.
> 3. Always follow the industry standards while coding.
> 4. After the development is done, review & fix the results without any bias before sending the responses.
>
> Regarding the assessment, consider this as an example.
> Students who have completed the 12th Standard or Intermediate. They choose to join an engineering college. Before joining the college, they want to take a Java-related course on an online platform. So they need to register themselves. To register, they should at least have scored more than 70% in their 12th standard. Anyone who scored less than 70% is not eligible to learn this course.
> Language to be used: Java. Follow the CLI mode. Follow all the requirements mentioned in the attachment.
> Handle the null values gracefully.
> There should not be any room for the errors and the exceptions should be gracefully handled

**Prompt 3**
```text
To follow the FIFO model, which type of queue we used?

## Limitations and follow-up risks
1. **Percentages are self-reported.** A rejected learner can retry with a higher number. A real system must verify marks. => Use the best way to resolve this issue.
2. **No authentication or roles.** Anyone at the terminal can drop a learner or correct a score. => Can be ignored. Because the requirement says no auth is required.
3. **One person, several ids** is not detected (no identity integration, out of scope). => Ignore as it is OOS.
4. **No persistence.** All data is lost on exit. => No worries, as it is an in-memory, we need to feed it again.
5. **Single JVM only.** `synchronized` does not protect several instances; that needs database transactions or locking.=> No DB is required for now. We can use only one instance.
6. **No audit trail** of score corrections, drops or promotions, and promoted learners are not notified. => Just print the logs.
7. An enrolled learner whose score is corrected below 70% keeps the seat until someone drops them. => Once enrolled, no one is allowed to change the scores. Because, during the allotment of the seat the person will gets validated and gets and entry.
8. Stress tests cannot prove thread safety; locking is checked by one test that depends on the service using its own monitor. => Include multiple tests for various scenarios. Cover all the edge, negative and false-positive cases as well. Maintain method docs instead of inline comments.

Set the maximum number of seats to 30. So that other eligible candidates need to wait. Once the old students complete the course, the person should be a dropper, and the FIFO person from the waitlist should get a chance in the classroom.

Did the requirement document provide this => correct score? If not, remove this functionality.
```

## AI suggestions and decisions
Decisions already filled in come from Prompt 3. Complete the blanks after your own review.

| # | AI suggestion | How verified | Decision |
|---|---|---|---|
| 1 | Treat exactly 70% as eligible | 69.99 / 70 / 70.01 tests | |
| 2 | Skip and retain ineligible waitlisted learners | (removed) | Superseded: no score changes |
| 3 | `correct-score` command | Removed; test confirms it is refused | Rejected: not in the requirement document |
| 4 | Keep a seat after a downward correction | (removed) | Superseded: no score changes |
| 5 | Result objects instead of exceptions | service tests | |
| 6 | `synchronized`, in memory, one instance | concurrency tests | Accepted (items 4 and 5) |
| 7 | Validate id before upper-casing | look-alike test | |
| 8 | Capacity as a start-up argument | 30-seat tests | Edited: fixed at 30 |
| 9 | Marks from a verified file, not typed by the learner | registry and CLI tests | |
| 10 | Refuse ineligible learners at entry; never queue them | `Eligibility` | |
| 11 | `java.util.logging` for the audit lines | `CourseWaitlistLoggingTest` | |
| 12 | `drop` lets a waitlisted learner leave | `Dropping` | |

## Changes from the AI's own review (not a substitute for yours)
- A byte-order mark broke the first piped command. Fixed, tested.
- Stress tests missed absent locking. Replaced the lock check with tests that pause a request midway.
- A marks-file header containing a space was rejected. Fixed, tested.

## Verification evidence
Ubuntu 24.04, JDK 21 compiling with `--release 17`, JUnit Jupiter 5.10.1.

- Main sources: `-Xlint:all -Xdoclint:all -Werror` passes (no warnings, Javadoc complete).
- 224 test executions (parameterized and repeated cases counted): all passed, ten runs in a row.
- Offline `mvn clean package`: BUILD SUCCESS, 224 passed.
- Demo script: 30 enrolled, 2 waitlisted, one drop promoted `S031`.

| Deliberate break | Tests that failed |
|---|---|
| 70% becomes ineligible | 3 |
| 31 seats instead of 30 | 25 |
| Capacity off by one | 94 |
| Last-in promoted instead of first | 49 |
| Drop does not promote | 71 |
| Eligibility check removed | 9 |
| Waitlist duplicate check removed | 1 |
| Id upper-cased before validation | 1 |
| All locking removed | 3 |
| Status read not locked | 2 |
| Promotion not logged | 1 |
| Repeated id allowed in marks file | 1 |
| Different lock type (should still pass) | 0 |

**Not verified:** Maven Central was unreachable, so Maven ran with Ubuntu's offline packages and
Surefire 2.22.3, not the 3.2.5 in `pom.xml` (plus a version alias for one plugin dependency).
Not run on a Java 17 runtime or on Windows. Race and timing-based tests are not proof.

## Your independent verification
- [ ] Ran `mvn clean verify` (record the result):
- [ ] Ran the demo script:
- [ ] Read the service class and can explain each rule:
- [ ] Broke one rule myself and saw a test fail:
