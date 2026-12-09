INSERT INTO settings (owner, name, value)
SELECT owners.owner,
       'memory',
       json_object(
           'records', COALESCE(
               (SELECT json_group_array(
                           json_object(
                               'timestamp',
                               strftime('%Y-%m-%dT%H:%M:%S', records.timestamp / 1000000, 'unixepoch')
                                   || '.' || printf('%06d', ((records.timestamp % 1000000) + 1000000) % 1000000)
                                   || 'Z',
                               'value', records.content
                           )
                       )
                FROM (SELECT timestamp, content
                      FROM memory_records
                      WHERE memory_records.owner = owners.owner
                      ORDER BY timestamp) AS records),
               json('[]')
           ),
           'readUpTo', (SELECT strftime(
                                       '%Y-%m-%dT%H:%M:%S',
                                       CAST(read_up_to.value AS INTEGER) / 1000000,
                                       'unixepoch'
                                   )
                                   || '.' || printf(
                                       '%06d',
                                       ((CAST(read_up_to.value AS INTEGER) % 1000000) + 1000000) % 1000000
                                   )
                                   || 'Z'
                        FROM settings AS read_up_to
                        WHERE read_up_to.owner = owners.owner
                          AND read_up_to.name = 'memory_read_up_to')
       )
FROM (SELECT owner
      FROM memory_records
      UNION
      SELECT owner
      FROM settings
      WHERE name = 'memory_read_up_to') AS owners;

DELETE FROM settings
WHERE name = 'memory_read_up_to';

DROP TABLE memory_records;
