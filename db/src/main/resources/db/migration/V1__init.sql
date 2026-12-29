CREATE TABLE users (
    user_id                 TEXT NOT NULL PRIMARY KEY,
    llm_connection_config   TEXT,
    main_circle_user_prompt TEXT,
    memory                  TEXT,
    last_ascii_key          TEXT
);

CREATE TABLE password_credentials (
    login         TEXT NOT NULL PRIMARY KEY,
    user_id       TEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    CONSTRAINT password_credentials_user_id_fk
        FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE
);

CREATE TABLE sessions (
    id_hash    TEXT NOT NULL PRIMARY KEY,
    user_id    TEXT NOT NULL,
    updated_at INTEGER NOT NULL,
    CONSTRAINT sessions_user_id_fk
        FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE
);

CREATE TABLE asyncs (
    user_id     TEXT NOT NULL,
    id          TEXT NOT NULL,
    launch_info TEXT NOT NULL,
    PRIMARY KEY (user_id, id),
    CONSTRAINT asyncs_user_id_fk
        FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE
);

CREATE TABLE messages_to_user (
    user_id   TEXT NOT NULL,
    timestamp INTEGER NOT NULL,
    message   TEXT NOT NULL,
    is_read   INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, timestamp),
    CONSTRAINT messages_to_user_user_id_fk
        FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE
);

CREATE TABLE events_queue (
    user_id   TEXT NOT NULL,
    timestamp INTEGER NOT NULL,
    event     TEXT NOT NULL,
    PRIMARY KEY (user_id, timestamp),
    CONSTRAINT events_queue_user_id_fk
        FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE
);

CREATE TABLE dialogs (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    description   TEXT NOT NULL UNIQUE,
    is_terminated INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE messages (
    dialog_id INTEGER NOT NULL,
    timestamp INTEGER NOT NULL,
    message   TEXT NOT NULL,
    PRIMARY KEY (dialog_id, timestamp),
    CONSTRAINT messages_dialog_id_fk
        FOREIGN KEY (dialog_id) REFERENCES dialogs (id) ON DELETE CASCADE
);

