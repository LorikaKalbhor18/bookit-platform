-- One database per service (see docs/database.md).
-- Runs only when the postgres-data volume is empty (first start).
CREATE DATABASE auth_db;
CREATE DATABASE event_db;
CREATE DATABASE booking_db;
CREATE DATABASE payment_db;
