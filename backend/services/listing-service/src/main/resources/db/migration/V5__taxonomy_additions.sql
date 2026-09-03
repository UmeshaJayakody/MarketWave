-- Models sold in Sri Lanka that the first taxonomy left out: performance cars, the Thar and
-- the G-Class, Mercedes-Benz commercial vehicles, and an adventure motorcycle. IDs continue
-- the stable numbering of V2 (ads keep pointing at the same model if a name is edited).
INSERT INTO vehicle_models (id, brand_id, category_id, slug, name) VALUES
    (187, 29, 1, 'mustang', 'Mustang'),
    (188, 13, 2, 'thar', 'Thar'),
    (189, 21, 2, 'g-class', 'G-Class'),
    (190, 21, 3, 'sprinter', 'Sprinter'),
    (191, 21, 4, 'x-class', 'X-Class'),
    (192, 16, 5, 'xpulse-200', 'XPulse 200'),
    (193, 21, 7, 'actros', 'Actros'),
    (194, 21, 8, 'tourismo', 'Tourismo');
