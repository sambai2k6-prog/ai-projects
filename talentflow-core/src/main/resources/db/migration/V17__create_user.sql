-- V17: JMIX application user table
-- Required by jmix-security-starter: UserRepository must be backed by a
-- persistent User entity with username/password/active columns.

CREATE TABLE USER_ (
    ID          UUID         NOT NULL DEFAULT gen_random_uuid(),
    USERNAME    VARCHAR(255) NOT NULL,
    PASSWORD    VARCHAR(255),
    FIRST_NAME  VARCHAR(255),
    LAST_NAME   VARCHAR(255),
    EMAIL       VARCHAR(255),
    ACTIVE      BOOLEAN      NOT NULL DEFAULT TRUE,
    TIME_ZONE_ID VARCHAR(255),
    VERSION     INT          NOT NULL DEFAULT 1,
    CREATE_TS   TIMESTAMPTZ  DEFAULT now(),
    CREATED_BY  VARCHAR(255),
    UPDATE_TS   TIMESTAMPTZ  DEFAULT now(),
    UPDATED_BY  VARCHAR(255),
    DELETE_TS   TIMESTAMPTZ,
    DELETED_BY  VARCHAR(255),
    CONSTRAINT PK_USER_ PRIMARY KEY (ID)
);

CREATE UNIQUE INDEX IDX_USER_USERNAME ON USER_ (USERNAME) WHERE DELETE_TS IS NULL;

-- Default admin user (password: admin — BCrypt encoded)
INSERT INTO USER_ (ID, USERNAME, PASSWORD, FIRST_NAME, LAST_NAME, EMAIL, ACTIVE)
VALUES (
    gen_random_uuid(),
    'admin',
    '$2a$10$7blqPuSCzBHnWskFnUHFU.sSSiMEaM6h0TL5.bHJ5xOGJJtyvpJ3u',
    'Administrator',
    '',
    'admin@talentflow.ai',
    TRUE
);
