-- Sample data: companies, branch offices, opening hours, rooms, offers, admins, employees.
-- Requires seed-massages.sql first. Safe to re-run (fixed IDs, ON CONFLICT DO NOTHING).
-- All sample accounts use password: Haslo123!
BEGIN;

CREATE EXTENSION IF NOT EXISTS pgcrypto;

INSERT INTO company (id, name, city) VALUES
  (1, 'Relax Studio', 'Warszawa'),
  (2, 'Zdrowe Plecy', 'Kraków'),
  (3, 'Bałtyk Spa', 'Gdańsk')
ON CONFLICT (id) DO NOTHING;

INSERT INTO branch_office (id, company_id, name, city, address) VALUES
  (1, 1, 'Relax Studio Mokotów',      'Warszawa', 'ul. Puławska 120'),
  (2, 1, 'Relax Studio Śródmieście',  'Warszawa', 'ul. Marszałkowska 84'),
  (3, 1, 'Relax Studio Wola',         'Warszawa', 'ul. Wolska 45'),
  (4, 2, 'Zdrowe Plecy Kazimierz',    'Kraków',   'ul. Józefa 12'),
  (5, 2, 'Zdrowe Plecy Krowodrza',    'Kraków',   'ul. Królewska 57'),
  (6, 3, 'Bałtyk Spa Wrzeszcz',       'Gdańsk',   'ul. Grunwaldzka 102'),
  (7, 3, 'Bałtyk Spa Sopot',          'Sopot',    'ul. Bohaterów Monte Cassino 30')
ON CONFLICT (id) DO NOTHING;

INSERT INTO company_open_time (id, branch_office_id, open_time, close_time) VALUES
  (1, 1, '08:00', '20:00'),
  (2, 2, '09:00', '21:00'),
  (3, 3, '10:00', '18:00'),
  (4, 4, '08:00', '18:00'),
  (5, 5, '09:00', '19:00'),
  (6, 6, '09:00', '20:00'),
  (7, 7, '10:00', '22:00')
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

-- Offers (massage IDs from seed-massages.sql). Prices in PLN.
INSERT INTO massage_for_company (id, company_id, massage_id, price, image_url) VALUES
  -- Relax Studio: relaxation / wellness
  (1, 1, 4, 180, NULL),   -- relaksacyjny
  (2, 1, 6, 160, NULL),   -- klasyczny
  (3, 1, 7, 200, NULL),   -- aromaterapeutyczny
  (4, 1, 14, 250, NULL),  -- gorącymi kamieniami
  (5, 1, 2, 140, NULL),   -- twarzy
  (6, 1, 15, 120, NULL),  -- głowy i karku
  -- Zdrowe Plecy: therapeutic
  (7, 2, 1, 220, NULL),   -- tkanek głębokich
  (8, 2, 3, 200, NULL),   -- korekcyjny
  (9, 2, 12, 210, NULL),  -- leczniczy
  (10, 2, 8, 190, NULL),  -- sportowy
  (11, 2, 13, 170, NULL), -- punktowy
  (12, 2, 6, 150, NULL),  -- klasyczny
  -- Bałtyk Spa: body / spa
  (13, 3, 10, 230, NULL), -- drenaż limfatyczny
  (14, 3, 11, 210, NULL), -- odchudzający
  (15, 3, 5, 180, NULL),  -- bańką chińską
  (16, 3, 9, 170, NULL),  -- refleksologiczny
  (17, 3, 4, 175, NULL),  -- relaksacyjny
  (18, 3, 14, 260, NULL)  -- gorącymi kamieniami
ON CONFLICT (id) DO NOTHING;

-- Users: admins (100-102), employees (110-120), clients (130-131).
INSERT INTO users (id, name, surname, email, password, role, date_of_birth)
SELECT id, name, surname, email, crypt('Haslo123!', gen_salt('bf', 10)), role, dob::date FROM (VALUES
  (100, 'Anna',      'Kowalska',    'admin.relax@example.com',      'ADMIN',    '1985-03-14'),
  (101, 'Piotr',     'Nowak',       'admin.plecy@example.com',      'ADMIN',    '1980-11-02'),
  (102, 'Magdalena', 'Wiśniewska',  'admin.baltyk@example.com',     'ADMIN',    '1988-06-25'),
  (110, 'Katarzyna', 'Zielińska',   'k.zielinska@example.com',      'EMPLOYEE', '1992-01-19'),
  (111, 'Tomasz',    'Lewandowski', 't.lewandowski@example.com',    'EMPLOYEE', '1990-07-08'),
  (112, 'Ewa',       'Kamińska',    'e.kaminska@example.com',       'EMPLOYEE', '1995-04-30'),
  (113, 'Michał',    'Wójcik',      'm.wojcik@example.com',         'EMPLOYEE', '1987-09-12'),
  (114, 'Agnieszka', 'Kaczmarek',   'a.kaczmarek@example.com',      'EMPLOYEE', '1993-12-03'),
  (115, 'Paweł',     'Mazur',       'p.mazur@example.com',          'EMPLOYEE', '1991-02-27'),
  (116, 'Joanna',    'Krawczyk',    'j.krawczyk@example.com',       'EMPLOYEE', '1996-05-16'),
  (117, 'Marcin',    'Piotrowski',  'm.piotrowski@example.com',     'EMPLOYEE', '1989-08-21'),
  (118, 'Natalia',   'Grabowska',   'n.grabowska@example.com',      'EMPLOYEE', '1994-10-09'),
  (119, 'Krzysztof', 'Pawłowski',   'k.pawlowski@example.com',      'EMPLOYEE', '1986-03-05'),
  (120, 'Aleksandra','Michalska',   'a.michalska@example.com',      'EMPLOYEE', '1997-11-28'),
  (130, 'Jan',       'Kowalczyk',   'jan.kowalczyk@example.com',    'USER',     '1999-04-17'),
  (131, 'Zofia',     'Dąbrowska',   'zofia.dabrowska@example.com',  'USER',     '2001-09-03')
) AS v(id, name, surname, email, role, dob)
ON CONFLICT DO NOTHING;

INSERT INTO admin (id, company_id) VALUES (100, 1), (101, 2), (102, 3)
ON CONFLICT (id) DO NOTHING;

INSERT INTO employee (id, company_id, branch_office_id, phone_number) VALUES
  (110, 1, 1, '501234567'),
  (111, 1, 1, '502345678'),
  (112, 1, 2, '503456789'),
  (113, 1, 3, '504567890'),
  (114, 2, 4, '505678901'),
  (115, 2, 4, '506789012'),
  (116, 2, 5, '507890123'),
  (117, 3, 6, '508901234'),
  (118, 3, 6, '509012345'),
  (119, 3, 7, '510123456'),
  (120, 3, 7, '511234567')
ON CONFLICT (id) DO NOTHING;

-- Which offers each employee can perform (massage_for_company IDs).
INSERT INTO handled_massage (employee_id, massage_id) VALUES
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

SELECT setval(pg_get_serial_sequence(t, 'id'), (SELECT max(id) FROM users))
  FROM (VALUES ('users')) s(t);
SELECT setval(pg_get_serial_sequence('company', 'id'),             (SELECT max(id) FROM company));
SELECT setval(pg_get_serial_sequence('branch_office', 'id'),       (SELECT max(id) FROM branch_office));
SELECT setval(pg_get_serial_sequence('company_open_time', 'id'),   (SELECT max(id) FROM company_open_time));
SELECT setval(pg_get_serial_sequence('room', 'id'),                (SELECT max(id) FROM room));
SELECT setval(pg_get_serial_sequence('massage_for_company', 'id'), (SELECT max(id) FROM massage_for_company));

COMMIT;
