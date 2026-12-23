-- MySQL DDL is not transactional. A failed prior attempt may have added some columns.
SET @ddl = IF(
    EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'innings' AND column_name = 'target_runs'),
    'SELECT 1', 'ALTER TABLE innings ADD COLUMN target_runs INT NULL AFTER bowling_team');
PREPARE migration_stmt FROM @ddl;
EXECUTE migration_stmt;
DEALLOCATE PREPARE migration_stmt;

SET @ddl = IF(
    EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'innings' AND column_name = 'delivery_count'),
    'SELECT 1', 'ALTER TABLE innings ADD COLUMN delivery_count INT NOT NULL DEFAULT 0 AFTER legal_balls');
PREPARE migration_stmt FROM @ddl;
EXECUTE migration_stmt;
DEALLOCATE PREPARE migration_stmt;

SET @ddl = IF(
    EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'deliveries' AND column_name = 'delivery_index'),
    'SELECT 1', 'ALTER TABLE deliveries ADD COLUMN delivery_index INT NULL AFTER innings_number');
PREPARE migration_stmt FROM @ddl;
EXECUTE migration_stmt;
DEALLOCATE PREPARE migration_stmt;

SET @ddl = IF(
    EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'deliveries' AND column_name = 'fielder_id'),
    'SELECT 1', 'ALTER TABLE deliveries ADD COLUMN fielder_id BIGINT NULL AFTER bowler_id');
PREPARE migration_stmt FROM @ddl;
EXECUTE migration_stmt;
DEALLOCATE PREPARE migration_stmt;

UPDATE innings i
SET delivery_count = (
    SELECT COUNT(*) FROM deliveries d
    WHERE d.match_id = i.match_id AND d.cycle = i.cycle AND d.innings_number = i.number
);

UPDATE deliveries d
JOIN (
    SELECT match_id, seq,
           ROW_NUMBER() OVER (PARTITION BY match_id, cycle, innings_number ORDER BY seq) AS delivery_ordinal
    FROM deliveries
) numbered ON numbered.match_id = d.match_id AND numbered.seq = d.seq
SET d.delivery_index = numbered.delivery_ordinal;

UPDATE innings second_innings
JOIN innings first_innings
  ON first_innings.match_id = second_innings.match_id
 AND first_innings.cycle = second_innings.cycle
 AND first_innings.number = 1
SET second_innings.target_runs = first_innings.runs + 1
WHERE second_innings.number = 2;

ALTER TABLE deliveries MODIFY COLUMN delivery_index INT NOT NULL;

SET @ddl = IF(
    EXISTS(SELECT 1 FROM information_schema.table_constraints WHERE table_schema = DATABASE() AND table_name = 'deliveries' AND constraint_name = 'uq_delivery_innings_index'),
    'SELECT 1', 'ALTER TABLE deliveries ADD CONSTRAINT uq_delivery_innings_index UNIQUE (match_id, cycle, innings_number, delivery_index)');
PREPARE migration_stmt FROM @ddl;
EXECUTE migration_stmt;
DEALLOCATE PREPARE migration_stmt;

SET @ddl = IF(
    EXISTS(SELECT 1 FROM information_schema.table_constraints WHERE table_schema = DATABASE() AND table_name = 'deliveries' AND constraint_name = 'fk_delivery_non_striker'),
    'SELECT 1', 'ALTER TABLE deliveries ADD CONSTRAINT fk_delivery_non_striker FOREIGN KEY (non_striker_id) REFERENCES players(id)');
PREPARE migration_stmt FROM @ddl;
EXECUTE migration_stmt;
DEALLOCATE PREPARE migration_stmt;

SET @ddl = IF(
    EXISTS(SELECT 1 FROM information_schema.table_constraints WHERE table_schema = DATABASE() AND table_name = 'deliveries' AND constraint_name = 'fk_delivery_fielder'),
    'SELECT 1', 'ALTER TABLE deliveries ADD CONSTRAINT fk_delivery_fielder FOREIGN KEY (fielder_id) REFERENCES players(id)');
PREPARE migration_stmt FROM @ddl;
EXECUTE migration_stmt;
DEALLOCATE PREPARE migration_stmt;
