# Rental Tracker

A Java command-line application for listing items, lending them to renters, and tracking returns. The app stores users, listings, and rental history in SQLite. Users register and log in before reaching the rental menu.

## Requirements

- Java 21 or newer
- Maven 3.9 or newer

## Build and test

```bash
mvn clean verify
```

The command compiles the application, runs the test suite against temporary SQLite databases, and generates a JaCoCo report at [`docs/coverage/index.html`](docs/coverage/index.html).

## Run

```bash
mvn -q compile exec:java
```

The application opens `data/app.db` and creates the database schema if needed. Each launch prompts users to log in or register. Registration stores a salted PBKDF2-HMAC-SHA-256 password hash; login verifies the entered password against that hash. Exiting clears the in-memory login session.

The checked-in seed database contains three demo accounts: `owner-a`, `owner-b`,
and `renter`. For local demonstrations only, all three use the password
`rental-demo-2026`; each account's database value is a separately salted
PBKDF2 hash. The two owners have three available listings each. Replace these
demo credentials before using the database outside a local demonstration.

## Run with Docker

Build the image from the repository root:

```bash
docker build -t rental-tracker .
```

Create a named volume and run the interactive application:

```bash
docker volume create rental-tracker-data
docker run --rm -it -v rental-tracker-data:/app/data rental-tracker
```

The image includes the seed database. Docker initializes a new named volume from
the image's `/app/data` directory; subsequent runs reuse the database and log
stored in that volume, so they survive container removal and image rebuilds.
The container runs as a non-root user. Docker and an internet connection for
image/dependency downloads are required; a local Java or Maven installation is
not.

## Features

- Register an account and securely store its password hash.
- Log in with an existing username and password; invalid credentials receive a generic, readable message.
- Log out when exiting the application.
- Every logged-in user can list items, view their own inventory, and delist or relist only their own items.
- Browse available listings from other users, inspect the owner and item details, and rent as the logged-in user.
- View active rentals for your own listings and confirm returns only for items you own.
- Validate account, listing, and rental fields in their domain entities before write operations reach the database.
- Close the database connection even if schema initialization fails, and show short user-facing errors instead of database details.
- Write structured UTC events to `data/app.log` for account, listing, rental, database, validation, and failure activity; passwords are redacted and never logged.
- Preserve rental history after returns and enforce item and rental status transitions in the service and domain model.
- Paginate item lists in groups of five.

## Input validation

Validation rules are defined once on each domain entity and invoked by the service before persistence:

- `User.validateUsername` and `User.validatePassword` are called by `AuthService.register` before the password is hashed and the user is inserted.
- `Item.validateListing` is called by `RentalService.listItem` before the item is inserted. It checks the owner ID, required text, and non-negative daily cost.
- `Rental.validateNewRental` is called by `RentalService.rent` before referenced records are loaded or a rental is inserted. It checks IDs, start time, and that the duration is at least one day.

Menu handlers collect input and pass it to the service; they do not duplicate these field rules. Repositories handle persistence, not domain validation. Calling a repository directly bypasses the entity validators: database constraints still reject some invalid values, but whitespace-only text can satisfy `NOT NULL`, and a direct user insert can bypass password hashing.

## Architecture

The application is organized into five layers:

| Layer | Package | Responsibility |
|---|---|---|
| Transport | `com.rental.transport` | Menus, prompts, and command-line output |
| Service | `com.rental.service` | Authentication, business rules, and rental workflows |
| Repository | `com.rental.repository` | SQL queries and typed database errors |
| Infrastructure | `com.rental.infrastructure` | SQLite connection, schema initialization, and PBKDF2 password hashing |
| Domain | `com.rental.domain` | Users, items, rentals, and lifecycle state machines |

`App` wires the layers together using constructor injection. `AuthService` depends on the `PasswordHasher` service port, implemented by `Pbkdf2PasswordHasher` in infrastructure.

## Item lifecycle

```text
AVAILABLE --rent--> RENTED --return--> AVAILABLE
AVAILABLE --delist------------------> UNLISTED
RENTED --delist---------------------> UNLISTED
UNLISTED --relist-------------------> AVAILABLE
```

If an item is delisted while rented, its return leaves it `UNLISTED`; it can then be relisted.

## Database

SQLite data is stored in `data/app.db`. The schema contains:

- `users` — owner and renter accounts
- `listed_items` — item listings and current status
- `rentals` — rental and return history
- `app_configuration` — retained for compatibility with the earlier single-owner version; the current multi-user flow does not use it

See [`docs/er-diagram.md`](docs/er-diagram.md) for table columns, constraints, and relationships.