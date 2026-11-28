-- Dane przykładowe dla bazy obiektowo-relacyjnej.
-- Odpowiednik docker/seed-sample-data.sql (te same ID i e-maile, dzięki czemu
-- po przełączeniu bazy w aplikacji konta i adresy URL pozostają poprawne).
-- Wymaga wcześniejszego seed-massages.sql. Hasło wszystkich kont: Haslo123!
BEGIN;

CREATE EXTENSION IF NOT EXISTS pgcrypto;

INSERT INTO company (id, name) VALUES
  (1, 'Relax Studio'),
  (2, 'Zdrowe Plecy'),
  (3, 'Bałtyk Spa')
ON CONFLICT (id) DO NOTHING;

-- Godziny otwarcia: ten sam przedział dla każdego dnia tygodnia (1..7)
CREATE FUNCTION pg_temp.every_day(p_open time, p_close time)
RETURNS opening_hours_t[]
LANGUAGE sql IMMUTABLE AS $$
    SELECT array_agg(ROW(d, p_open, p_close)::opening_hours_t ORDER BY d)
    FROM generate_series(1, 7) AS d
$$;

INSERT INTO branch_office (id, company_id, name, address, opening_hours) VALUES
  (1, 1, 'Relax Studio Mokotów',     ROW('ul. Puławska 120',              'Warszawa', '02-620')::address_t, pg_temp.every_day('08:00', '20:00')),
  (2, 1, 'Relax Studio Śródmieście', ROW('ul. Marszałkowska 84',          'Warszawa', '00-514')::address_t, pg_temp.every_day('09:00', '21:00')),
  (3, 1, 'Relax Studio Wola',        ROW('ul. Wolska 45',                 'Warszawa', '01-201')::address_t, pg_temp.every_day('10:00', '18:00')),
  (4, 2, 'Zdrowe Plecy Kazimierz',   ROW('ul. Józefa 12',                 'Kraków',   '31-056')::address_t, pg_temp.every_day('08:00', '18:00')),
  (5, 2, 'Zdrowe Plecy Krowodrza',   ROW('ul. Królewska 57',              'Kraków',   '30-081')::address_t, pg_temp.every_day('09:00', '19:00')),
  (6, 3, 'Bałtyk Spa Wrzeszcz',      ROW('ul. Grunwaldzka 102',           'Gdańsk',   '80-244')::address_t, pg_temp.every_day('09:00', '20:00')),
  (7, 3, 'Bałtyk Spa Sopot',         ROW('ul. Bohaterów Monte Cassino 30','Sopot',    '81-759')::address_t, pg_temp.every_day('10:00', '22:00'))
ON CONFLICT (id) DO NOTHING;

INSERT INTO room (id, branch_office_id, room_number) VALUES
  (1, 1, '1'), (2, 1, '2'), (3, 1, '3'),
  (4, 2, '101'), (5, 2, '102'),
  (6, 3, 'A'), (7, 3, 'B'),
  (8, 4, '1'), (9, 4, '2'),
  (10, 5, '1'), (11, 5, '2'), (12, 5, '3'),
  (13, 6, '10'), (14, 6, '11'),
  (15, 7, 'Morska'), (16, 7, 'Bursztynowa')
ON CONFLICT (id) DO NOTHING;

INSERT INTO massage_for_company (id, company_id, massage_id, price, duration_minutes, image_url) VALUES
  -- Relax Studio
  (1, 1, 4, 180, 55, NULL),
  (2, 1, 6, 160, 55, NULL),
  (3, 1, 7, 200, 55, NULL),
  (4, 1, 14, 250, 55, NULL),
  (5, 1, 2, 140, 55, NULL),
  (6, 1, 15, 120, 55, NULL),
  -- Zdrowe Plecy
  (7, 2, 1, 220, 55, NULL),
  (8, 2, 3, 200, 55, NULL),
  (9, 2, 12, 210, 55, NULL),
  (10, 2, 8, 190, 55, NULL),
  (11, 2, 13, 170, 55, NULL),
  (12, 2, 6, 150, 55, NULL),
  -- Bałtyk Spa
  (13, 3, 10, 230, 55, NULL),
  (14, 3, 11, 210, 55, NULL),
  (15, 3, 5, 180, 55, NULL),
  (16, 3, 9, 170, 55, NULL),
  (17, 3, 4, 175, 55, NULL),
  (18, 3, 14, 260, 55, NULL)
ON CONFLICT (id) DO NOTHING;

-- Użytkownicy trafiają do tabel potomnych; rola wynika z tabeli.
INSERT INTO admin (id, name, surname, email, password_hash, date_of_birth, company_id) VALUES
  (100, 'Anna',      'Kowalska',   'admin.relax@example.com',  crypt('Haslo123!', gen_salt('bf', 10)), '1985-03-14', 1),
  (101, 'Piotr',     'Nowak',      'admin.plecy@example.com',  crypt('Haslo123!', gen_salt('bf', 10)), '1980-11-02', 2),
  (102, 'Magdalena', 'Wiśniewska', 'admin.baltyk@example.com', crypt('Haslo123!', gen_salt('bf', 10)), '1988-06-25', 3)
ON CONFLICT DO NOTHING;

INSERT INTO employee (id, name, surname, email, password_hash, date_of_birth, branch_office_id, phone_number) VALUES
  (110, 'Katarzyna', 'Zielińska',   'k.zielinska@example.com',   crypt('Haslo123!', gen_salt('bf', 10)), '1992-01-19', 1, '501234567'),
  (111, 'Tomasz',    'Lewandowski', 't.lewandowski@example.com', crypt('Haslo123!', gen_salt('bf', 10)), '1990-07-08', 1, '502345678'),
  (112, 'Ewa',       'Kamińska',    'e.kaminska@example.com',    crypt('Haslo123!', gen_salt('bf', 10)), '1995-04-30', 2, '503456789'),
  (113, 'Michał',    'Wójcik',      'm.wojcik@example.com',      crypt('Haslo123!', gen_salt('bf', 10)), '1987-09-12', 3, '504567890'),
  (114, 'Agnieszka', 'Kaczmarek',   'a.kaczmarek@example.com',   crypt('Haslo123!', gen_salt('bf', 10)), '1993-12-03', 4, '505678901'),
  (115, 'Paweł',     'Mazur',       'p.mazur@example.com',       crypt('Haslo123!', gen_salt('bf', 10)), '1991-02-27', 4, '506789012'),
  (116, 'Joanna',    'Krawczyk',    'j.krawczyk@example.com',    crypt('Haslo123!', gen_salt('bf', 10)), '1996-05-16', 5, '507890123'),
  (117, 'Marcin',    'Piotrowski',  'm.piotrowski@example.com',  crypt('Haslo123!', gen_salt('bf', 10)), '1989-08-21', 6, '508901234'),
  (118, 'Natalia',   'Grabowska',   'n.grabowska@example.com',   crypt('Haslo123!', gen_salt('bf', 10)), '1994-10-09', 6, '509012345'),
  (119, 'Krzysztof', 'Pawłowski',   'k.pawlowski@example.com',   crypt('Haslo123!', gen_salt('bf', 10)), '1986-03-05', 7, '510123456'),
  (120, 'Aleksandra','Michalska',   'a.michalska@example.com',   crypt('Haslo123!', gen_salt('bf', 10)), '1997-11-28', 7, '511234567')
ON CONFLICT DO NOTHING;

INSERT INTO client (id, name, surname, email, password_hash, date_of_birth) VALUES
  (130, 'Jan',   'Kowalczyk', 'jan.kowalczyk@example.com',   crypt('Haslo123!', gen_salt('bf', 10)), '1999-04-17'),
  (131, 'Zofia', 'Dąbrowska', 'zofia.dabrowska@example.com', crypt('Haslo123!', gen_salt('bf', 10)), '2001-09-03')
ON CONFLICT DO NOTHING;

INSERT INTO handled_massage (employee_id, massage_for_company_id) VALUES
  (110, 1), (110, 2), (110, 3), (110, 6),
  (111, 2), (111, 4), (111, 5),
  (112, 1), (112, 3), (112, 5), (112, 6),
  (113, 1), (113, 2), (113, 4),
  (114, 7), (114, 8), (114, 9),
  (115, 10), (115, 11), (115, 12),
  (116, 7), (116, 9), (116, 10), (116, 12),
  (117, 13), (117, 14), (117, 15),
  (118, 16), (118, 17), (118, 18),
  (119, 13), (119, 15), (119, 17),
  (120, 14), (120, 16), (120, 18)
ON CONFLICT DO NOTHING;

SELECT setval('users_id_seq', (SELECT max(id) FROM users));
SELECT setval(pg_get_serial_sequence('company', 'id'),             (SELECT max(id) FROM company));
SELECT setval(pg_get_serial_sequence('branch_office', 'id'),       (SELECT max(id) FROM branch_office));
SELECT setval(pg_get_serial_sequence('room', 'id'),                (SELECT max(id) FROM room));
SELECT setval(pg_get_serial_sequence('massage_for_company', 'id'), (SELECT max(id) FROM massage_for_company));

COMMIT;
