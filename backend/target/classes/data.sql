INSERT IGNORE INTO dishes (id, name, description, price, category, protein, spice_level, image_url, on_shelf, created_at, updated_at) VALUES
(1, 'Kung Pao Chicken', 'Classic Sichuan dish, chicken stir-fried with peanuts and dried chili', 22.00, 'Chinese', 'Chicken', 'Medium', '/images/seed/image_01_s-1770018186746.jpg', 1, NOW(), NOW()),
(2, 'Caesar Salad', 'Fresh romaine lettuce with Parmesan and Caesar dressing', 28.50, 'Light Meal', 'None', 'None', '/images/seed/image_02_s-1770018009551.jpg', 1, NOW(), NOW()),
(3, 'Salmon Sashimi Set', 'Fresh salmon sashimi with rice and miso soup', 45.00, 'Japanese', 'Fish', 'None', '/images/seed/image_03_s-1770692954543.jpg', 1, NOW(), NOW()),
(4, 'Tomato Pasta', 'Classic Italian tomato pasta with fresh basil', 26.50, 'Western', 'None', 'None', '/images/seed/image_04_s-1770692909319.jpg', 1, NOW(), NOW()),
(5, 'Tom Yum Soup', 'Thai hot & sour shrimp soup with lemongrass, galangal, lime leaves', 32.00, 'Southeast Asian', 'Shrimp', 'Hot', '/images/seed/image_05_s-1754039039182.jpg', 1, NOW(), NOW()),
(6, 'Chicken Quinoa Bowl', 'Low-fat high-protein grilled chicken with quinoa, avocado, veggies', 35.80, 'Light Meal', 'Chicken', 'None', '/images/seed/image_06_s-1743568100509.jpg', 1, NOW(), NOW()),
(7, 'Mapo Tofu', 'Sichuan classic, soft tofu with spicy minced meat', 18.00, 'Chinese', 'Tofu, Pork', 'Medium', '/images/seed/image_07_s-1704480348317.jpg', 1, NOW(), NOW()),
(8, 'Korean Bibimbap', 'Stone-pot mixed rice with veggies, fried egg, and chili sauce', 30.00, 'Korean', 'Egg', 'Mild', '/images/seed/image_08_s-1716432256417.jpg', 1, NOW(), NOW()),
(9, 'Classic Beef Burger', 'Angus beef patty with lettuce, tomato, onion', 38.00, 'Western', 'Beef', 'None', '/images/seed/image_09_s-1714595571538.jpg', 1, NOW(), NOW());

INSERT IGNORE INTO dish_allergens (dish_id, allergen) VALUES
(1, 'Peanuts'),
(2, 'Dairy'), (2, 'Egg'),
(3, 'Fish'),
(4, 'Gluten'),
(5, 'Shellfish'),
(7, 'Soy'),
(8, 'Egg'), (8, 'Soy'),
(9, 'Gluten'), (9, 'Dairy');

INSERT IGNORE INTO dish_option_groups (id, dish_id, name, required, sort_order) VALUES
(1, 2, 'Add-ons', 0, 1),
(2, 4, 'Pasta Type', 1, 1),
(3, 4, 'Add-ons', 0, 2),
(4, 6, 'Base', 1, 1),
(5, 8, 'Add-ons', 0, 1),
(6, 9, 'Bun', 1, 1),
(7, 9, 'Sauce', 1, 2),
(8, 9, 'Add-ons', 0, 3);

INSERT IGNORE INTO dish_options (id, group_id, name, price_delta, sort_order) VALUES
(1, 1, 'Grilled Chicken', 6.00, 1),
(2, 1, 'Bacon', 5.00, 2),
(3, 1, 'Avocado', 4.00, 3),
(4, 2, 'Spaghetti', 0.00, 1),
(5, 2, 'Fusilli', 0.00, 2),
(6, 2, 'Penne', 0.00, 3),
(7, 3, 'Bacon', 5.00, 1),
(8, 3, 'Cheese', 3.00, 2),
(9, 4, 'Quinoa', 0.00, 1),
(10, 4, 'Brown Rice', 0.00, 2),
(11, 4, 'Mixed Grains', 0.00, 3),
(12, 5, 'Cheese', 3.00, 1),
(13, 5, 'Fried Egg', 2.00, 2),
(14, 5, 'Beef Slices', 8.00, 3),
(15, 6, 'Plain', 0.00, 1),
(16, 6, 'Whole Wheat', 0.00, 2),
(17, 7, 'Ketchup', 0.00, 1),
(18, 7, 'Mustard', 0.00, 2),
(19, 7, 'Mayo', 0.00, 3),
(20, 7, 'BBQ', 0.00, 4),
(21, 8, 'Cheese', 3.00, 1),
(22, 8, 'Bacon', 5.00, 2),
(23, 8, 'Fried Egg', 2.00, 3);
