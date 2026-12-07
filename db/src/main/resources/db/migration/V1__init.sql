CREATE TABLE users (
    user_id               TEXT NOT NULL PRIMARY KEY,
    llm_connection_config TEXT
);

CREATE TABLE tasks (
    task_id     TEXT NOT NULL PRIMARY KEY,
    user_id     TEXT NOT NULL,
    title       TEXT NOT NULL,
    is_archived INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT tasks_user_id_fk
        FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE
);

CREATE INDEX tasks_user_id_index
    ON tasks (user_id);

CREATE TABLE messages (
    task_id   TEXT NOT NULL,
    timestamp INTEGER NOT NULL,
    message   TEXT NOT NULL,
    PRIMARY KEY (task_id, timestamp),
    CONSTRAINT messages_task_id_fk
        FOREIGN KEY (task_id) REFERENCES tasks (task_id) ON DELETE CASCADE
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

CREATE TABLE dialogs (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    description   TEXT NOT NULL UNIQUE,
    is_terminated INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE dialog_messages (
    dialog_id INTEGER NOT NULL,
    timestamp INTEGER NOT NULL,
    message   TEXT NOT NULL,
    PRIMARY KEY (dialog_id, timestamp),
    CONSTRAINT dialog_messages_dialog_id_fk
        FOREIGN KEY (dialog_id) REFERENCES dialogs (id) ON DELETE CASCADE
);
