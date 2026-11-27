# Deliverables & Review Checklist

Tick each box (`[x]`) in a PR as the item is completed. The team lead verifies everything
before the final review.

## Repository contents
- [x] Working CLI application (`mvn -q compile exec:java` starts it)
- [x] Required tests all passing (`mvn verify`)
- [x] Test coverage report committed (`docs/coverage/index.html`)
- [x] Seeded DB file `data/app.db` with at least two users and six available listings across two owners; credentials are hashed
- [x] ER diagram of the 3 domain tables and owner-setup configuration table (columns, constraints, relationships) in `docs/er-diagram.md`
- [x] Dockerfile builds the app and declares `/app/data` as a persistent volume
- [ ] Docker image build and restart persistence verified (Docker unavailable in the implementation environment)
- [ ] Git history shows changes merged through reviewed PRs (review approval is not verified from local history)
  - [x] Feature branches merged via PRs #1, #2, #6, #7, and #8
  - [ ] PR review approvals confirmed (Gitea review API access returned 403)
  - [x] Small, focused commits
  - [x] Clear commit messages (see CONTRIBUTING.md)

## Automated tests (real temp SQLite, no mocks)
### Data layer (repository)
- [x] Insert users, items, rentals
- [x] Query by ID and by filter
- [x] Bad inputs fail correctly without crashing
- [x] Update item status and rental status

### Constraints (repository, exact exception type asserted)
- [x] Duplicate username -> UNIQUE
- [x] Rental pointing to non-existent item -> FOREIGN KEY
- [x] Item missing required field -> NOT NULL
- [x] Item with out-of-range status -> CHECK

### Behaviour (service layer)
State transitions
- [x] Registration creates an account; login loads the same account on a later launch
- [x] Listing sets item to `available`
- [x] Recording a rental sets item to `rented`
- [x] Confirming return sets item to `available`
- [x] ...unless it was delisted while out -> stays `unlisted`

Business rules
- [x] Already-rented item cannot be rented again
- [x] Delisted item cannot be selected for rental
- [x] Rental records use the authenticated user's account as renter
- [x] Users cannot rent their own items
- [x] Only the listing owner can delist, relist, or confirm a return
- [x] Browse listings excludes the current user's own items and unavailable items
- [x] End time = start time + number of days entered

Authentication
- [x] Registration stores a salted password hash, never the plaintext password
- [x] Correct password succeeds; wrong password and unknown username are rejected identically
- [x] Duplicate usernames and blank registration fields receive readable messages

Validation
- [x] User validation rejects blank usernames and passwords
- [x] Item validation rejects missing owner/name/description and negative cost
- [x] Rental validation rejects invalid references, missing start times and non-positive durations
- [x] Services invoke entity validation before write operations reach repositories

### Quality bar
- [x] Every case above has a test
- [x] Normal AND edge cases covered
- [x] Tests isolated (each builds own data; pass in any order)

### Coverage snapshot
The current JaCoCo report measures **75% instruction coverage** and **59% branch
coverage**. It is below the 100% target. The legacy `AppConfigurationRepository`
is retained for compatibility but is not used by the current multi-user flow;
application startup wiring, repository mapping/error paths, and some menu
control paths also remain untested. These gaps are visible in
[`docs/coverage/index.html`](coverage/index.html).

## Features (demo-ready)
- [x] App prompts for login or registration at each launch
- [x] Registration stores a salted password hash, not the plaintext password
- [x] Login rejects incorrect credentials with a readable, generic message
- [x] Exit clears the in-memory login session
- [x] Main menu loop with clean Exit (DB connection closed)
- [x] List an item (name, description, cost per day)
- [x] Browse available listings owned by other users, showing each listing owner
- [x] Renting uses the logged-in user; no renter name is entered manually
- [x] Paginated lists (5 per page, next/previous only when they exist, back to menu)
- [x] Inventory + item detail with delist / relist
- [x] Rent another user's listing with the logged-in account as renter
- [x] Confirm a return (rental closed, `returned_at` set, item status correct)
- [x] Rentals never deleted (history preserved)
- [x] State machine enforced in code, not only by DB CHECK

## Database failure handling
- [x] Typed exception: cannot open database
- [x] Typed exception: constraint violation
- [x] Typed exception: not found
- [x] Typed exception: mapping exception
- [x] Repository catches `SQLException` and throws the typed exception
- [x] Menu shows a friendly message and returns to menu instead of crashing
- [x] Database connection is closed if schema initialization fails
- [x] Unexpected startup and database errors do not expose internal messages to users

## Structured logging
- [x] Log entries include a UTC timestamp, severity, event name, and context fields
- [x] Log account, validation, database, listing, rental, return, and connection lifecycle events
- [x] Password values are redacted and never written in plaintext or hashed form

## Be ready to demonstrate
- [x] Register an account and reach the main menu
- [x] Log out by exiting and log back in on the next launch
- [x] Reject a wrong password with a readable message
- [x] List an item under one account, then browse and rent it from another account
- [x] Confirm a return as the listing owner
- [x] Viewing inventory and delisting
- [x] Running the test suite
- [ ] Running with Docker and confirming data survives a container restart

## Be ready to explain
- [x] How the layered architecture is enforced in the codebase
- [x] How ownership checks are enforced at the service layer
- [x] How database exceptions are caught and handled in the repository layer