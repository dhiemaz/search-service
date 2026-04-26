-- Airlines master data
CREATE TABLE airlines (
    iata_code VARCHAR(2) PRIMARY KEY,
    name VARCHAR(100) NOT NULL
);

INSERT INTO airlines (iata_code, name) VALUES
    ('AA', 'American Airlines'),
    ('UA', 'United Airlines'),
    ('DL', 'Delta Air Lines'),
    ('BA', 'British Airways'),
    ('LH', 'Lufthansa'),
    ('AF', 'Air France'),
    ('EK', 'Emirates'),
    ('SQ', 'Singapore Airlines');

-- Airports master data
CREATE TABLE airports (
    iata_code VARCHAR(3) PRIMARY KEY,
    name VARCHAR(150) NOT NULL
);

INSERT INTO airports (iata_code, name) VALUES
    ('LAX', 'Los Angeles International'),
    ('JFK', 'New York John F. Kennedy'),
    ('LHR', 'London Heathrow'),
    ('CDG', 'Paris Charles de Gaulle'),
    ('DXB', 'Dubai International'),
    ('SIN', 'Singapore Changi'),
    ('ORD', 'Chicago O''Hare'),
    ('SFO', 'San Francisco International');