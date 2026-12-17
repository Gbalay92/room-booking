# ADR 0001: Transactional outbox with a polling relay

- **Status:** Accepted
- **Date:** 2026-12-15

## Context

Creating a booking must also publish a `BookingCreated` event to Kafka. PostgreSQL and Kafka do not share a
transaction, so writing to both directly (dual write) fails in two ways, both reproduced in this project:

- Kafka is unavailable after the commit: the booking exists and its event is lost.
- The transaction rolls back after publishing: the event describes a booking that does not exist.

`@TransactionalEventListener(AFTER_COMMIT)` removes the second failure, but not the first.

Volume is low (a few events per minute) and consumers tolerate a delay of a few seconds.

## Decision

- The use case inserts the event into `outbox_event` **in the same transaction** as the booking.
- A relay inside the application polls every second for up to 50 pending events, using
  `SELECT ... FOR UPDATE SKIP LOCKED` and a partial index on pending rows.
- The relay publishes with `roomId` as the key, **waits for the broker acknowledgement**, and only then sets
  `published_at`. The row locks are held until that transaction commits.
- On failure the relay stops the batch and retries on the next run, so later events do not overtake the failed one.
- Published events are deleted after 7 days. Pending events are never deleted.

## Alternatives considered

| Alternative | Why it was rejected |
|---|---|
| Publish directly from the use case | Dual write: events can be lost or describe bookings that do not exist |
| `@TransactionalEventListener(AFTER_COMMIT)` | The event is lost if the application or Kafka fails after the commit |
| Debezium (CDC on the PostgreSQL WAL) | Lower latency and no polling, but it needs logical replication and another service to run and monitor. If it stops, its replication slot retains WAL and can fill the disk. Not justified at this volume |
| Mark as published before sending | A crash in between loses the event |

## Consequences

- **At-least-once delivery.** A crash between the acknowledgement and the commit publishes the event again.
  Consumers must deduplicate by `eventId`. Debezium would not remove this requirement.
- Bookings do not depend on Kafka: while it is down, events accumulate and are published when it returns.
- Events are published with a delay of about one second, and the database gets one small query per second per instance.
- **Ordering per room is only guaranteed with one application instance.** With several, `SKIP LOCKED` lets two relays
  publish events of the same room concurrently. Before scaling out with more event types, allow a single active relay
  (for example with an advisory lock).
- **An event that always fails blocks the ones behind it.** There is no retry limit; the age of the oldest pending
  event should be monitored.
- The relay holds a database connection while it waits for Kafka, which is why producer timeouts are short.

## When to revisit

Move to Debezium if consumers need sub-second latency, if polling becomes a measurable load, or if several services
need the same mechanism. The table and the event contract can be kept: only the relay is replaced.
