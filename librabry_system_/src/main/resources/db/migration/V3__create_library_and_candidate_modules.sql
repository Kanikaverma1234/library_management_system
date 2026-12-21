ALTER TABLE libraries
    ADD COLUMN timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata';

CREATE TABLE library_floors (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    library_id UUID NOT NULL,
    floor_number INTEGER NOT NULL,
    name VARCHAR(100) NOT NULL,
    description TEXT,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_library_floors_library FOREIGN KEY (library_id) REFERENCES libraries (id),
    CONSTRAINT uq_library_floors_number UNIQUE (library_id, floor_number),
    CONSTRAINT uq_library_floors_id_library UNIQUE (id, library_id)
);

CREATE TABLE rooms (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    library_id UUID NOT NULL,
    floor_id UUID,
    name VARCHAR(120) NOT NULL,
    description TEXT,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rooms_library FOREIGN KEY (library_id) REFERENCES libraries (id),
    CONSTRAINT fk_rooms_floor_library FOREIGN KEY (floor_id, library_id)
        REFERENCES library_floors (id, library_id),
    CONSTRAINT uq_rooms_library_name UNIQUE (library_id, name),
    CONSTRAINT uq_rooms_id_library UNIQUE (id, library_id)
);

CREATE TABLE seats (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    library_id UUID NOT NULL,
    room_id UUID NOT NULL,
    seat_number VARCHAR(50) NOT NULL,
    seat_type VARCHAR(50) NOT NULL DEFAULT 'STANDARD',
    status VARCHAR(30) NOT NULL DEFAULT 'AVAILABLE',
    description TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_seats_library FOREIGN KEY (library_id) REFERENCES libraries (id),
    CONSTRAINT fk_seats_room_library FOREIGN KEY (room_id, library_id) REFERENCES rooms (id, library_id),
    CONSTRAINT uq_seats_room_number UNIQUE (room_id, seat_number),
    CONSTRAINT ck_seats_status CHECK (status IN ('AVAILABLE', 'OCCUPIED', 'MAINTENANCE', 'INACTIVE'))
);

ALTER TABLE users
    ADD CONSTRAINT uq_users_id_library UNIQUE (id, library_id);

CREATE TABLE candidates (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    library_id UUID NOT NULL,
    user_id UUID NOT NULL UNIQUE,
    candidate_code VARCHAR(100) NOT NULL,
    full_name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,
    phone_number VARCHAR(30) NOT NULL,
    address TEXT NOT NULL,
    date_of_birth DATE,
    gender VARCHAR(30),
    emergency_contact VARCHAR(30),
    photo_path VARCHAR(500),
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    registration_date TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_candidates_library FOREIGN KEY (library_id) REFERENCES libraries (id),
    CONSTRAINT fk_candidates_user_library FOREIGN KEY (user_id, library_id) REFERENCES users (id, library_id),
    CONSTRAINT uq_candidates_library_code UNIQUE (library_id, candidate_code),
    CONSTRAINT ck_candidates_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'BLOCKED'))
);

CREATE TABLE candidate_sequences (
    library_id UUID NOT NULL,
    sequence_year INTEGER NOT NULL,
    last_value BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (library_id, sequence_year),
    CONSTRAINT fk_candidate_sequences_library FOREIGN KEY (library_id) REFERENCES libraries (id)
);

DO $$
BEGIN
    IF EXISTS (
        SELECT lower(library_code)
        FROM libraries
        GROUP BY lower(library_code)
        HAVING count(*) > 1
    ) THEN
        RAISE EXCEPTION 'Cannot add case-insensitive library code uniqueness: duplicates exist.';
    END IF;
    IF EXISTS (
        SELECT library_id, lower(name)
        FROM rooms
        GROUP BY library_id, lower(name)
        HAVING count(*) > 1
    ) THEN
        RAISE EXCEPTION 'Cannot add case-insensitive room name uniqueness: duplicates exist.';
    END IF;
    IF EXISTS (
        SELECT room_id, lower(seat_number)
        FROM seats
        GROUP BY room_id, lower(seat_number)
        HAVING count(*) > 1
    ) THEN
        RAISE EXCEPTION 'Cannot add case-insensitive seat number uniqueness: duplicates exist.';
    END IF;
END
$$;

CREATE UNIQUE INDEX idx_libraries_code_lower_unique ON libraries (lower(library_code));
CREATE UNIQUE INDEX idx_rooms_library_name_lower_unique ON rooms (library_id, lower(name));
CREATE UNIQUE INDEX idx_seats_room_number_lower_unique ON seats (room_id, lower(seat_number));

CREATE INDEX idx_library_floors_library_status ON library_floors (library_id, status);
CREATE INDEX idx_rooms_library_status ON rooms (library_id, status);
CREATE INDEX idx_rooms_floor_id ON rooms (floor_id);
CREATE INDEX idx_seats_library_status ON seats (library_id, status);
CREATE INDEX idx_seats_room_status ON seats (room_id, status);
CREATE INDEX idx_candidates_library_status ON candidates (library_id, status);
CREATE INDEX idx_candidates_library_name ON candidates (library_id, lower(full_name));
CREATE INDEX idx_candidates_library_email ON candidates (library_id, lower(email));
CREATE INDEX idx_candidates_registration_date ON candidates (registration_date);

CREATE OR REPLACE FUNCTION update_modified_timestamp()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_libraries_updated_at
    BEFORE UPDATE ON libraries
    FOR EACH ROW EXECUTE FUNCTION update_modified_timestamp();
CREATE TRIGGER trg_users_updated_at
    BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION update_modified_timestamp();
CREATE TRIGGER trg_library_floors_updated_at
    BEFORE UPDATE ON library_floors
    FOR EACH ROW EXECUTE FUNCTION update_modified_timestamp();
CREATE TRIGGER trg_rooms_updated_at
    BEFORE UPDATE ON rooms
    FOR EACH ROW EXECUTE FUNCTION update_modified_timestamp();
CREATE TRIGGER trg_seats_updated_at
    BEFORE UPDATE ON seats
    FOR EACH ROW EXECUTE FUNCTION update_modified_timestamp();
CREATE TRIGGER trg_candidates_updated_at
    BEFORE UPDATE ON candidates
    FOR EACH ROW EXECUTE FUNCTION update_modified_timestamp();
