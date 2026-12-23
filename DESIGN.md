# Design Specification: Course Waitlist

## 1. Scope
One offering with 30 seats: enroll, drop and FIFO promotion. No starter project was supplied,
so this is the CLI plus in-memory fallback.

## 2. Service boundary
`Main` (I/O) -> `CommandProcessor` (parse, format) -> `CourseWaitlistService` (rules, state)
-> `MarksRegistry` (verified marks; `CsvMarksRegistry` reads them once at start-up).

## 3. Data
- `Learner(id, percentage)`: immutable verified record; `BigDecimal` keeps the boundary exact.
- `enrolled`: `LinkedHashSet<String>`.
- `waitlist`: `LinkedHashSet<String>` used as the FIFO queue.

**Why this queue:** it keeps arrival order, rejects duplicates, and finds or removes a learner
anywhere in the queue in constant time. `ArrayDeque` would need a linear search for both.
`PriorityQueue` orders by priority, not arrival. It does not implement Java's `Queue` interface;
the head is the first element in iteration order.

## 4. API
| Operation | Statuses |
|---|---|
| `enroll(id)` | ENROLLED, WAITLISTED, ALREADY_ENROLLED, ALREADY_WAITLISTED, NOT_ELIGIBLE, NOT_VERIFIED, INVALID_REQUEST |
| `drop(id)` | DROPPED (may promote), REMOVED_FROM_WAITLIST, NOT_FOUND, INVALID_REQUEST |
| `snapshot()` | Immutable copy of state |

Null or malformed input returns INVALID_REQUEST. Constructor misuse throws.

## 5. Rules
**Prerequisite:** verified percentage >= 70.

**Invariants:** seats used <= 30; an id is in at most one of enrolled or waitlist;
no seat is free while anyone is waiting.

**Ineligible learners** are refused at enrollment and never stored. Marks cannot change during a run,
so an ineligible learner can never reach the front of the queue; no skip or retain step is needed.

**Promotion:** a drop from a seat moves the longest-waiting learner into it.

## 6. Concurrency, persistence, audit
Public service methods are `synchronized`, which is enough for one instance. No persistence.
`java.util.logging` records outcomes and promotions; rejected raw input is never echoed.

## 7. Assumptions
1. Exactly 70% is eligible (the brief also says "more than 70%": please confirm).
2. A verified marks record implies 12th / Intermediate is completed.
3. Completing the course is recorded with `drop`.
4. "Enroll once" means one active record. After a drop, a learner may apply again at the back.
5. A waitlisted learner may use `drop` to leave the queue (not stated in the brief).
6. Ids are case-insensitive. Names are not collected.

## 8. Tradeoffs
| Choice | Benefit | Cost |
|---|---|---|
| Marks from a file, not typed | Learners cannot inflate marks | Someone must supply the file |
| Reject a whole file on one bad row | No learner silently missing | Start-up fails until fixed |
| One lock per service | Simple and atomic | No parallelism |
| Fixed 30 seats | Matches the request | Changing it needs a rebuild |

## 9. Traceability
| Acceptance criterion | Tests |
|---|---|
| 1 Capacity and prerequisite | `ThirtySeats`, `Eligibility`, `LearnerTest` |
| 2 Full course, duplicates | `ThirtySeats`, `Duplicates` |
| 3 Drop and promotion | `ThirtySeats`, `Dropping`, `CourseWaitlistModelTest` |
| 4 Ineligible learners | `Eligibility` |
| 5 Invalid requests | `FalsePositives`, `CsvMarksRegistryTest`, `CommandProcessorTest`, `MainTest` |
| 6 Coverage and concurrency | all of the above, `CourseWaitlistConcurrencyTest`, `CourseWaitlistLoggingTest` |
