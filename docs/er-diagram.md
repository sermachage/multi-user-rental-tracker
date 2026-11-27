# Rental Tracker ER Diagram

The diagram reflects the SQLite schema created by `Database`. The three core
tables are `users`, `listed_items`, and `rentals`; `app_configuration` is also
shown separately because the schema retains it for compatibility with the
earlier single-owner version.

```mermaid
erDiagram
    users ||--o{ listed_items : owns
    users ||--o{ rentals : rents
    listed_items ||--o{ rentals : "has rental history"
    users ||--o| app_configuration : selected_owner

    users {
        INTEGER id PK "NOT NULL, AUTOINCREMENT"
        TEXT username UK "NOT NULL"
        TEXT password "NULLABLE; salted PBKDF2-HMAC-SHA-256 hash"
        TEXT created_at "NOT NULL, DEFAULT CURRENT_TIMESTAMP"
    }

    listed_items {
        INTEGER item_id PK "NOT NULL, AUTOINCREMENT"
        INTEGER owner_id FK "NOT NULL REFERENCES users.id"
        TEXT item_name "NOT NULL"
        TEXT description "NOT NULL"
        INTEGER cost_per_day "NOT NULL, CHECK cost_per_day >= 0"
        TEXT status "NOT NULL, CHECK status IN available, rented, unlisted"
        TEXT created_at "NOT NULL, DEFAULT CURRENT_TIMESTAMP"
    }

    rentals {
        INTEGER rental_id PK "NOT NULL, AUTOINCREMENT"
        INTEGER item_id FK "NOT NULL REFERENCES listed_items.item_id"
        INTEGER renter_id FK "NOT NULL REFERENCES users.id"
        TEXT start_time "NOT NULL"
        TEXT end_time "NOT NULL"
        TEXT returned_at "NULLABLE"
        TEXT status "NOT NULL, CHECK status IN active, closed"
    }

    app_configuration {
        INTEGER singleton_id PK "CHECK singleton_id = 1"
        INTEGER owner_id FK "NOT NULL REFERENCES users.id"
    }
```

SQLite enables foreign-key enforcement on the application's database
connection. Every user may own multiple listings and may rent multiple items;
each rental refers to one listing and one renter. `app_configuration` can hold
at most one selected owner and is not used by the current multi-user flow.

Passwords are nullable only to support older rows. Newly registered and seeded
accounts store salted hashes, never plaintext passwords.
