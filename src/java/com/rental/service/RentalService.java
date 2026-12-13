package com.rental.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.rental.domain.*;
import com.rental.infrastructure.StructuredLogger;
import com.rental.repository.*;

/** Enforces user, listing, rental, and return rules. */
public class RentalService {
    /** Service-level categories for failures the transport presents to the user. */
    public enum ErrorCategory {
        CONSTRAINT,
        NOT_FOUND,
        MAPPING,
        DATABASE,
        OTHER
    }

    private final UserRepository users;
    private final ItemRepository items;
    private final RentalRepository rentals;

    /** Creates the rental workflows using repositories for users, items and rentals. */
    public RentalService(UserRepository users, ItemRepository items, RentalRepository rentals) {
        this.users = users;
        this.items = items;
        this.rentals = rentals;
    }

    /** Classifies service and persistence failures without exposing repository types to transport. */
    public ErrorCategory errorCategory(RuntimeException exception) {
        if (exception instanceof ConstraintViolationException) {
            return ErrorCategory.CONSTRAINT;
        }
        if (exception instanceof NotFoundException) {
            return ErrorCategory.NOT_FOUND;
        }
        if (exception instanceof MappingException) {
            return ErrorCategory.MAPPING;
        }
        if (exception instanceof DatabaseException) {
            return ErrorCategory.DATABASE;
        }
        return ErrorCategory.OTHER;
    }

    /** Lists one owner. */
    public List<Item> inventory(long ownerId) {
        return items.findByOwner(ownerId);
    }

    /** Lists available listings from other users, excluding the current user's own items. */
    public List<Item> availableListings(long currentUserId) {
        return items.findAvailableNotOwnedBy(currentUserId);
    }

    /** Lists active rentals belonging to an owner, sorted by due date in the repository. */
    public List<Rental> activeRentals(long ownerId) {
        return rentals.findActiveByOwner(ownerId);
    }

    /** Finds the user who owns an item for display. */
    public User findItemOwner(Item item) {
        return users.findById(item.ownerId()).orElseThrow(
                () -> new NotFoundException("Owner not found"));
    }

    /** Finds the item in an owner's rental record. */
    public Item findRentalItem(long ownerId, Rental rental) {
        return findOwnedItem(ownerId, rental.itemId());
    }

    /** Finds the renter named in a rental record. */
    public User findRentalRenter(Rental rental) {
        return users.findById(rental.renterId()).orElseThrow(
                () -> new NotFoundException("Renter not found"));
    }

    /** Finds an item and validates its owner. */
    public Item findOwnedItem(long ownerId, long itemId) {
        Item item = items.findById(itemId).orElseThrow(
                () -> new NotFoundException("Item not found: " + itemId));
        if (!item.ownerId().equals(ownerId)) {
            throw new NotFoundException("Item not found: " + itemId);
        }
        return item;
    }

    /** Finds a rental and validates that its item belongs to the owner. */
    public Rental findOwnedRental(long ownerId, long rentalId) {
        Rental rental = rentals.findById(rentalId).orElseThrow(
                () -> new NotFoundException("Rental not found: " + rentalId));
        Item item = findOwnedItem(ownerId, rental.itemId());
        if (item.status() == ItemStatus.AVAILABLE && rental.status() == RentalStatus.ACTIVE) {
            throw new NotFoundException("Rental not found: " + rentalId);
        }
        return rental;
    }

    /** Lists an item and starts its lifecycle. */
    public Item listItem(long ownerId, String name, String description, int costPerDay) {
        try {
            Item.validateListing(ownerId, name, description, costPerDay);
        } catch (IllegalArgumentException exception) {
            StructuredLogger.application().log(StructuredLogger.Level.WARN, "validation.failed",
                    Map.of("entity", "Item", "reason", exception.getMessage()));
            throw exception;
        }
        Item listed = items.insert(Item.newListing(ownerId, name.trim(), description.trim(), costPerDay));
        StructuredLogger.application().log(StructuredLogger.Level.INFO, "item.listed",
                Map.of("item_id", listed.itemId(), "owner_id", ownerId));
        return listed;
    }

    /** Delists an owned item. */
    public Item delist(long ownerId, long itemId) {
        Item item = findOwnedItem(ownerId, itemId);
        ItemStatus target = item.status() == ItemStatus.RENTED ? ItemStatus.UNLISTED : ItemStatus.UNLISTED;
        Item delisted = items.updateStatus(item.withStatus(item.status().transitionTo(target)));
        StructuredLogger.application().log(StructuredLogger.Level.INFO, "item.delisted",
                Map.of("item_id", itemId, "owner_id", ownerId));
        return delisted;
    }

    /** Relists an unlisted item, unless it still has an active rental. */
    public Item relist(long ownerId, long itemId) {
        Item item = findOwnedItem(ownerId, itemId);
        if (rentals.hasActiveRental(itemId)) {
            StructuredLogger.application().log(StructuredLogger.Level.WARN, "operation.rejected",
                    Map.of("op", "item.relist", "reason", "active_rental", "item_id", itemId));
            throw new IllegalStateException("Cannot relist an item while it is rented");
        }
        Item relisted = items.updateStatus(item.withStatus(item.status().transitionTo(ItemStatus.AVAILABLE)));
        StructuredLogger.application().log(StructuredLogger.Level.INFO, "item.relisted",
                Map.of("item_id", itemId, "owner_id", ownerId));
        return relisted;
    }

    /** Records the current user's rental of another user's available item. */
    public Rental rent(long renterId, long itemId, int days) {
        LocalDateTime start = LocalDateTime.now().withNano(0);
        try {
            Rental.validateNewRental(itemId, renterId, start, days);
        } catch (IllegalArgumentException exception) {
            StructuredLogger.application().log(StructuredLogger.Level.WARN, "validation.failed",
                    Map.of("entity", "Rental", "reason", exception.getMessage()));
            throw exception;
        }
        User renter = users.findById(renterId).orElseThrow(
                () -> new NotFoundException("User not found: " + renterId));
        Item item = items.findById(itemId).orElseThrow(
                () -> new NotFoundException("Item not found: " + itemId));
        if (item.ownerId().equals(renter.id())) {
            StructuredLogger.application().log(StructuredLogger.Level.WARN, "operation.rejected",
                    Map.of("op", "rental.create", "reason", "own_item", "item_id", itemId));
            throw new IllegalStateException("You cannot rent your own item");
        }
        if (item.status() != ItemStatus.AVAILABLE) {
            StructuredLogger.application().log(StructuredLogger.Level.WARN, "operation.rejected",
                    Map.of("op", "rental.create", "reason", "item_unavailable", "item_id", itemId));
            throw new IllegalStateException("Only available items can be rented");
        }
        Rental rental = rentals.insert(Rental.newRental(itemId, renter.id(), start, days));
        items.updateStatus(item.withStatus(item.status().transitionTo(ItemStatus.RENTED)));
        StructuredLogger.application().log(StructuredLogger.Level.INFO, "rental.created",
                Map.of("rental_id", rental.rentalId(), "item_id", itemId, "renter_id", renter.id()));
        return rental;
    }

    /** Closes a rental and returns the item to AVAILABLE or leaves it UNLISTED. */
    public Rental confirmReturn(long ownerId, long rentalId) {
        Rental rental = findOwnedRental(ownerId, rentalId);
        if (rental.status() != RentalStatus.ACTIVE) {
            StructuredLogger.application().log(StructuredLogger.Level.WARN, "operation.rejected",
                    Map.of("op", "return.confirm", "reason", "rental_already_closed",
                            "rental_id", rentalId));
            throw new IllegalStateException("Rental is already closed");
        }
        Item item = findOwnedItem(ownerId, rental.itemId());
        Rental closed = rentals.update(rental.closedAt(LocalDateTime.now().withNano(0)));
        if (item.status() == ItemStatus.RENTED) {
            items.updateStatus(item.withStatus(item.status().transitionTo(ItemStatus.AVAILABLE)));
        }
        StructuredLogger.application().log(StructuredLogger.Level.INFO, "return.confirmed",
                Map.of("rental_id", closed.rentalId(), "item_id", item.itemId(), "owner_id", ownerId));
        return closed;
    }

}
