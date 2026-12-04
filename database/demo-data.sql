-- Optional synthetic inventory for a dedicated demo database after Flyway has migrated it.
INSERT INTO public.products (id, name, price, quantity, category, minimum_stock)
VALUES
    (6101, 'Kompaktsteuerung CPU 1214C',                    389.90,  18, 'AUTOMATION',             5),
    (6102, 'Frequenzumrichter 1,5 kW',                     468.50,   3, 'AUTOMATION',             5),
    (6103, 'Linearführung mit Kugelwagen und Dichtung',     119.90,  43, 'MECHANICAL_COMPONENTS', 20),
    (6104, 'Hutschienen-Netzteil 24 V / 10 A',             189.00,   4, 'ELECTRICAL_COMPONENTS',  4),
    (6105, 'Fotoelektrischer Reflexionssensor',             68.40,   0, 'SENSORS',               10),
    (6106, 'Energiekette mit Trennstegen',                  42.75,  81, 'MECHANICAL_COMPONENTS', 25),
    (6107, 'Durchgangsklemme 2,5 mm²',                       1.80, 260, 'ELECTRICAL_COMPONENTS', 80),
    (6108, 'Magnetventil 5/2, 24 V DC',                     74.90,   3, 'PNEUMATICS',             6),
    (6109, 'Rillenkugellager 6205-2RS',                     12.60, 137, 'MECHANICAL_COMPONENTS', 40),
    (6110, 'Sicherheitsrelais 24 V AC/DC',                 219.50,   7, 'AUTOMATION',             3),
    (6111, 'Induktiver Näherungssensor M12',                37.90,   0, 'SENSORS',                6),
    (6112, 'Sensorleitung M12, 5 m',                       17.20, 115, 'OTHER',                 30),
    (6113, 'Druckluft-Wartungseinheit',                    153.80,   8, 'PNEUMATICS',              2)
ON CONFLICT (id) DO NOTHING;
