CREATE TABLE settings (
    owner TEXT NOT NULL,
    name  TEXT NOT NULL,
    value TEXT NOT NULL,
    PRIMARY KEY (owner, name)
);

INSERT INTO settings (owner, name, value)
SELECT owner, 'memory_read_up_to', CAST(timestamp AS TEXT)
FROM memory_read_up_to;

DROP TABLE memory_read_up_to;
