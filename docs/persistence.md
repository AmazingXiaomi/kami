# Card Authorization Persistence Design

## Overview

The `card-persistence` module contains schema DDL, JPA-style entities, and MyBatis mapper definitions that back the card authorization and provisioning flows. It models the relationships between cards, the projects they are issued for, known devices and IP addresses, and an auditable usage trail.

The database artifacts target MySQL 8.x but are compatible with H2 in MySQL compatibility mode for lightweight testing. All identifiers use monotonic `BIGINT` primary keys with foreign-key enforcement, and frequently queried columns are indexed to support lookups used by generation and runtime authorization.

## Tables

### `project_type`
- Describes a logical project or integration surface that can issue cards.
- Key columns: `code` (business identifier), `name`, `description`, `is_active` flag.
- Referenced by `card_key` and `card_use_log` for scoping.

### `card_key`
- Represents a tokenized card credential.
- Key columns: `card_token` (unique lookup key), `card_type`, embedded status fields (`status`, `status_changed_at`, `status_reason`), lifecycle timestamps (`issued_at`, `activated_at`, `expires_at`, `revoked_at`).
- Foreign key: `project_type_id` → `project_type.id`.
- Indexed for project lookup and status filters to support generation pools and authorization checks.

### `card_device`
- Captures devices that have successfully interacted with a card.
- Key columns: `device_identifier`, optional `device_fingerprint`, `is_trusted`, `last_verified_at`.
- Foreign key: `card_id` → `card_key.id` with cascade delete.
- Unique constraint on `(card_id, device_identifier)` ensures idempotent registration.

### `card_ip`
- Tracks IP addresses seen for a card.
- Key columns: `ip_address`, `is_trusted`, `first_seen_at`, `last_seen_at`.
- Foreign key: `card_id` → `card_key.id` with cascade delete.
- Unique constraint on `(card_id, ip_address)` assists in enrichment during auth flows.

### `card_use_log`
- Auditable log of card usage outcomes.
- Key columns: `outcome`, `result_code`, optional `amount`/`currency`, `occurred_at`.
- Foreign keys: `card_id` → `card_key.id`, `project_type_id` → `project_type.id`, optional `card_device_id` → `card_device.id`.
- Indexed for recent activity lookups by card and project.

## Domain model

Entities live in `com.example.card.persistence.domain` and follow typical JPA conventions (annotations, Lombok data classes):

- `ProjectType`
- `CardKey`
- `CardDevice`
- `CardIp`
- `CardUseLog`

Domain enums reside in `domain.enums`:

- `CardType` – card form factor (`PHYSICAL`, `VIRTUAL`, `SINGLE_USE`, `TOKENIZED`).
- `CardStatus` – lifecycle markers (`PENDING`, `ACTIVE`, `SUSPENDED`, `REVOKED`, `EXPIRED`).
- `UsageOutcome` – authorization result categories (`APPROVED`, `DECLINED`, `SOFT_DECLINE`, `ERROR`).

`CardStatusDetail` in `domain.value` is embedded within `CardKey` to group status information. MyBatis mappings expose its nested fields for both reads and writes.

## MyBatis persistence layer

Mapper interfaces live in `com.example.card.persistence.mybatis` with accompanying XML under `src/main/resources/mybatis/mapper`. Each mapper supports:

- Complete CRUD for `project_type` and `card_key` (including targeted lifecycle updates and batch insert for card issuance).
- Device/IP lookup utilities (`findTrustedByCard`, `updateTrust`, `updateLastSeen`), mirroring operations used during auth fingerprints.
- Usage logging with single and batch inserts plus recency queries for cards and projects.

`mybatis-config.xml` registers the domain packages as type aliases, enables underscore-to-camel-case mapping, and wires mapper XML resources. DataSource settings are externalized via `${...}` placeholders so the configuration can be reused in different environments.

## Testing and validation

`MyBatisIntegrationTest` boots an H2 in-memory database (MySQL compatibility mode), executes the DDL, and exercises the mappers end-to-end:

1. Inserts a project type and several card keys (single and batch).
2. Walks a lifecycle transition (activate → suspend → revoke) and validates lookups.
3. Registers trusted devices and IP addresses, updates their trust metadata, and queries for the trusted sets.
4. Writes individual and batched usage logs, ensuring recent-history queries return the expected ordering and counts.

This lightweight integration test guards the mapper XML against schema drift and confirms that enum/value object handling works across the JDBC boundary.

## Operational notes

- Timestamps rely on database defaults for creation columns; application layers should populate `occurred_at`, `issued_at`, and other business times explicitly.
- The schema intentionally omits `ON UPDATE CURRENT_TIMESTAMP` clauses to remain compatible with H2; application code should manage `updated_at` columns on mutation.
- Foreign keys cascade deletes from `card_key` to dependent device/IP/log rows to prevent orphaned entries when cards are invalidated.
- Additive schema changes should extend the DDL and update mapper result sets in lockstep to keep integration tests passing.

This module can be imported into a larger Spring/MyBatis stack by pointing MyBatis to the packaged `mybatis-config.xml` and executing the DDL during migrations. The provided tests demonstrate the expected persistence behavior across the core card entities.
