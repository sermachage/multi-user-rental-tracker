# Learning Notes (plain-English)

Short, non-technical explanations of what we built and how the pieces fit together.
A new section is added after every step.

---

## The big picture: our app is like a restaurant

| Restaurant | Our app | Job |
|---|---|---|
| The **waiter** who talks to customers | **Transport** | Shows menus, asks questions, reads answers. Makes no decisions. |
| The **manager** who enforces house rules | **Service** | Decides "can this item be rented?" |
| The **storeroom clerk** | **Repository** | The only one allowed to fetch or store things in the storeroom (database). |
| The **storeroom door and keys** | **Infrastructure** | Opens the connection to the database file. |
| The **password lock** | **Password hasher** | Turns a password into a salted hash before it is saved. |
| The **menu vocabulary** (dish names, order slips) | **Domain** | The shared words everyone uses: User, Item, Rental. |
| The **storeroom** itself | **SQLite file** | Where information is kept so it survives when the app closes. |

The waiter never walks into the storeroom, and the clerk never talks to customers.
Everyone passes information down the line, and only down.
That keeps things tidy: if we change how the menu looks, the storeroom is untouched.

---

## Step 1: Setting up the workshop

**What we did:** created an empty, organised project folder and the team's ground rules.

| Piece | In plain words |
|---|---|
| **Maven / `pom.xml`** | A shopping list plus an assistant. It lists the tools and libraries we need (the SQLite driver, the test tool, the coverage tool), fetches them, and builds and tests the project with one command. |
| **Java 21** | The language we write in, version 21. |
| **`.gitignore`** | A "don't pack these" list. Build leftovers and personal editor settings stay out of the shared project. |
| **Package folders** | One labelled drawer per layer (domain, service, ...) so everyone knows where code belongs. |
| **`App.java`** | The "on" switch of the program. For now it only prints a title, to prove the build works. |
| **`CONTRIBUTING.md`** | The team handbook: how to work on your own copy, how to ask for review, how to name things. |
| **`DELIVERABLES.md`** | The checklist of everything the assignment wants handed in. |
| **Git and GitHub** | Git is a time machine for your files that remembers every saved change. GitHub is the shared online home where the team's copies meet. |
| **Branches** | Everyone works on their own *photocopy* of the project so nobody breaks the original. |
| **Pull request (PR)** | Raising your hand: "I finished something, please check it before it goes into the original." A teammate reviews and approves it. |
| **Protected `main`** | `main` is the master copy. A lock on it means changes only get in after review. |

**How it connects:** this step builds the workshop. Nothing works yet, but everything built later goes into these drawers, is built by Maven, and is shared through these Git rules.

---

## Step 2: The Domain (our shared vocabulary)

**What we did:** defined the *things* in our app and the *rules for an item's life*, with no database and no menus yet.

| Piece | In plain words |
|---|---|
| **User** | A person's card: id, username, password hash, sign-up time. The same card type is used for owners and renters. |
| **Item** | A listing card: name, description, price per day, status, owner. |
| **Rental** | A loan slip: which item, who borrowed it, start, due date, return time, status. |
| **Record (Java)** | A card that is *sealed* once written. To change something you write a fresh copy, so two people can never accidentally scribble on the same card. |
| **ItemStatus** | The traffic light for an item: **available**, **rented** or **unlisted**. |
| **State machine** | The traffic-light rulebook. From each state only certain moves are allowed, for example you can't rent an unlisted item. |
| **RentalStatus** | A loan slip is either **active** (item is out) or **closed** (item came back). It only goes one way. |
| **Exception** | A loud alarm that rings when someone breaks a rule, instead of silently doing the wrong thing. |
| **Tests** | A robot inspector that checks every rule. If someone changes a rule by mistake, the robot complains. |

**The item's life:**

```
 listed -> AVAILABLE --rent--> RENTED --return--> AVAILABLE
              |                   |
            delist              delist (while out)
              v                   v
            UNLISTED  <-----------+
              |
            relist (only when the item is not out)
              v
           AVAILABLE
```

**How it connects to everything else:**
- The **Service** (manager) will ask the rulebook before changing any status: "is this move allowed?"
- The **Repository** (clerk) will turn database rows into these cards and cards back into rows.
- The **Transport** (waiter) will show data from these cards on screen.
- All of them use the same cards, so everyone speaks the same language.
- The Domain depends on nobody. It is the dictionary everyone else reads.

**Why keep record constructors unvalidated?** The Service calls each entity's validator before
writing user input. Constructors stay simple so repository tests can still build invalid records and
prove that SQLite constraints are a second line of defense.

---

## Where we are on the map

```
[Step 1 DONE] workshop + rules
[Step 2 DONE] vocabulary + item life rules
[Step 3 DONE] storeroom door + shelves (database connection and tables)
[Step 4 DONE    ] storeroom clerk (repositories + error alarms)
[Step 5 DONE    ] manager (services)
[Step 6 DONE     ] waiter (menus)
[Step 7  DONE ] seed data, diagram, coverage report
[Step 8 DONE] account registration, login and password hashing
[Step 9 DONE] multi-user listings, rentals and ownership checks
[Step 10 DONE] entity validation before persistence
[Step 11 DONE] clean failures and database resource cleanup
[Step 12 DONE] structured operational logging
[Step 13 DONE] Docker image and persistent data volume <- you are here
```

---

## Step 8: Accounts and passwords

**What we did:** replaced automatic owner selection with an account prompt. A person can register
or log in, then use the existing rental menu. Exiting clears the current user from the menu session.

| Piece | In plain words |
|---|---|
| **AuthService** | The account desk: it registers users and checks login credentials before the menu opens. |
| **PasswordHasher** | A service-layer promise for safely storing and checking passwords. |
| **Pbkdf2PasswordHasher** | The infrastructure implementation: it uses a random salt and PBKDF2-HMAC-SHA-256 to save a password hash. |
| **AuthenticationException** | A readable registration or login failure that does not expose database details. |

The database stores the hash, never the entered password. The checked-in demo seed now includes
`owner-a`, `owner-b`, and `renter`; each has a separate salted hash for the documented demo
password. These credentials are for local demonstration only.

---

## Step 9: Sharing listings between users

**What we did:** made the logged-in account the identity for every rental action. Each person sees
their own inventory, while browsing shows only available items owned by other people. The renter
name is no longer typed in because the session already identifies the renter.

| Piece | In plain words |
|---|---|
| **Available listings query** | A shelf view that shows available items but hides your own items. |
| **Renter account id** | The signed-in user's account is recorded on the rental, rather than a name entered at the prompt. |
| **Service ownership checks** | The manager checks who owns a listing before allowing it to be delisted, relisted or returned. It also refuses to rent your own item. |
| **Owner in listing details** | Each browse row identifies the person lending the item. |

These checks are in the service, not just the menu. A caller cannot bypass ownership rules by
calling the service with another user's item id.

---

## Step 10: Checking input before saving

**What we did:** moved field rules into one validator per entity. Services ask those validators
before saving accounts, listings or rentals, so blank names and invalid prices or durations are
rejected before a write reaches SQLite.

| Entity | Checks |
|---|---|
| **User** | Username and registration password must not be blank; usernames are trimmed for storage. |
| **Item** | Owner id must be positive, name and description must contain text, and daily cost cannot be negative. |
| **Rental** | Item/renter ids must be positive, a start time is required, and duration must be at least one day. |

The service remains the boundary between untrusted menu input and the repositories. It validates
the submitted fields first, then performs lookups needed to confirm account, item, and ownership references.

---

## Step 11: Failing cleanly

**What we did:** made database startup cleanup explicit. If SQLite opens but schema setup fails,
the connection is closed before the application reports a typed database error. At the CLI boundary,
expected errors get readable messages while database internals and unexpected exception details stay hidden.

| Situation | What happens |
|---|---|
| Database open or schema setup fails | Any connection already opened is closed, and startup reports that the database is unavailable. |
| Database operation fails in the menu | The user sees a short database message; SQL details stay internal to the exception. |
| Unexpected menu failure | The menu displays a generic recoverable message instead of exception internals. |
| Normal exit | The application closes the shared connection through try-with-resources. |

---

## Step 12: Leaving a trail

**What we did:** added one structured logger shared across the application. It appends UTC
timestamped entries with a level, event name and context to `data/app.log`. Authentication,
validation, repository failures, item listings, rentals, returns and database lifecycle events
all use the same format.

Password fields are redacted by the logger, and application code does not add either plaintext
passwords or hashes to log context. The log file is ignored by Git because it is runtime data,
not source or a coverage deliverable.

---

## Step 13: Running in a container

**What we did:** added a multi-stage Docker build. Maven compiles the Java 21
application and gathers its runtime libraries in the build stage; the final
image contains only a Java runtime, the application, its dependencies, and the
seed SQLite database.

The container runs as a non-root user. `/app/data` is a Docker volume, so the
database and structured log stay available when a container is removed or
recreated. The README shows how to build the image and run it with a named
volume. Docker was not available in the implementation environment, so the
image build and restart-persistence demo remain to be verified.
