ALTER TABLE rooms
    DROP CONSTRAINT uq_rooms_library_name;

DROP INDEX idx_rooms_library_name_lower_unique;

CREATE UNIQUE INDEX uq_rooms_library_floor_name_lower_unique
    ON rooms (library_id, floor_id, lower(name))
    WHERE floor_id IS NOT NULL;

CREATE UNIQUE INDEX uq_rooms_library_unassigned_name_lower_unique
    ON rooms (library_id, lower(name))
    WHERE floor_id IS NULL;
