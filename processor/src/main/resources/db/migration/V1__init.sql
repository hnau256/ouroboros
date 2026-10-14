CREATE TABLE tasks (
    task_id     TEXT NOT NULL PRIMARY KEY,
    is_archived INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE messages (
    task_id   TEXT NOT NULL,
    timestamp INTEGER NOT NULL,
    role      TEXT NOT NULL,
    message   TEXT NOT NULL,
    PRIMARY KEY (task_id, timestamp),
    CONSTRAINT messages_task_id_fk
        FOREIGN KEY (task_id) REFERENCES tasks (task_id) ON DELETE CASCADE
);
