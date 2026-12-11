-- Settings typed by the owner on the setup screens (SMS account, social media
-- app keys, KRA eTIMS device, the shop's internet address). They win over the
-- values in the settings file (.env / application.properties). Secret values
-- (API keys, KRA's cmcKey) are stored encrypted, never in plain text.
CREATE TABLE app_settings (
    name        VARCHAR(60)    PRIMARY KEY,
    value       VARCHAR(4000)  NOT NULL,
    secret      BOOLEAN        NOT NULL DEFAULT FALSE,
    updated_by  BIGINT         REFERENCES users (id),
    updated_at  TIMESTAMPTZ    NOT NULL
);

-- Which KRA system signed an invoice: SANDBOX (KRA's test system) or
-- PRODUCTION. When the shop goes live, invoices that only reached the test
-- system are sent again to the real one.
ALTER TABLE etims_invoices ADD COLUMN kra_environment VARCHAR(10);
