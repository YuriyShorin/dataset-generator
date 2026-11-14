--liquibase formatted sql
--changeset team3:001-extension dbms:postgresql
CREATE EXTENSION IF NOT EXISTS btree_gist WITH SCHEMA stroypartner;
-- Shared extension may predate this project; intentionally preserve it.
--rollback SELECT 1;
