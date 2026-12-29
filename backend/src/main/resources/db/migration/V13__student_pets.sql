CREATE TABLE student_pets (
    owner_id BIGINT NOT NULL PRIMARY KEY,
    pet_name VARCHAR(20) NOT NULL,
    species VARCHAR(12) NOT NULL,
    coat VARCHAR(12) NOT NULL,
    accessory VARCHAR(12) NOT NULL,
    dock_edge VARCHAR(12) NOT NULL,
    dock_percent INT NOT NULL,
    visible BOOLEAN NOT NULL,
    skipped BOOLEAN NOT NULL,
    CHECK (dock_percent BETWEEN 0 AND 100),
    FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
