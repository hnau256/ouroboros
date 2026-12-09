CREATE TABLE memory_read_up_to (
    owner     TEXT NOT NULL PRIMARY KEY,
    timestamp INTEGER NOT NULL
);

INSERT INTO memory_read_up_to (owner, timestamp)
SELECT owner, MAX(timestamp)
FROM memory_records
WHERE is_new = 0
GROUP BY owner;

ALTER TABLE memory_records DROP COLUMN is_new;
