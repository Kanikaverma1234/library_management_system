ALTER TABLE seats
    ADD COLUMN row_label VARCHAR(20),
    ADD COLUMN block_number INTEGER,
    ADD COLUMN column_number INTEGER;

WITH parsed_seats AS (
    SELECT id,
           upper(substring(seat_number from '^([A-Za-z]{1,20})')) AS row_label,
           substring(seat_number from '[0-9]+$')::INTEGER AS column_number,
           row_number() OVER (
               PARTITION BY room_id,
                   upper(substring(seat_number from '^([A-Za-z]{1,20})')),
                   substring(seat_number from '[0-9]+$')::INTEGER
               ORDER BY seat_number, id
           ) AS position_rank
    FROM seats
    WHERE seat_number ~ '^[A-Za-z]{1,20}[- ]?[1-9][0-9]{0,5}$'
)
UPDATE seats AS seat
SET row_label = parsed.row_label,
    block_number = 1,
    column_number = parsed.column_number
FROM parsed_seats AS parsed
WHERE seat.id = parsed.id
  AND parsed.position_rank = 1;

ALTER TABLE seats
    ADD CONSTRAINT ck_seats_layout_position
        CHECK ((block_number IS NULL OR block_number > 0)
            AND (column_number IS NULL OR column_number > 0)
            AND ((row_label IS NULL AND block_number IS NULL AND column_number IS NULL)
                OR (row_label IS NOT NULL AND block_number IS NOT NULL AND column_number IS NOT NULL)));

CREATE UNIQUE INDEX uq_seats_room_layout_position
    ON seats (room_id, row_label, block_number, column_number)
    WHERE row_label IS NOT NULL AND block_number IS NOT NULL AND column_number IS NOT NULL;
