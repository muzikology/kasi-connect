INSERT INTO categories (name, slug, sort_order) VALUES
    ('Food and drink', 'food', 1),
    ('Groceries', 'groceries', 2),
    ('Beauty and hair', 'beauty', 3),
    ('Clothing and shoes', 'clothing', 4),
    ('Home services', 'home-services', 5),
    ('Motor and transport', 'motor', 6),
    ('Tech and repairs', 'tech', 7),
    ('Other services', 'other', 8);

INSERT INTO categories (parent_id, name, slug, sort_order)
SELECT p.id, c.name, c.slug, c.sort_order
FROM (VALUES
    ('food', 'Kota and fast food', 'kota', 1),
    ('food', 'Shisanyama and braai', 'shisanyama', 2),
    ('food', 'Home-cooked meals', 'home-cooking', 3),
    ('food', 'Baked goods', 'baking', 4),
    ('groceries', 'Spaza shop', 'spaza', 1),
    ('groceries', 'Fruit and vegetables', 'produce', 2),
    ('beauty', 'Hair salon', 'salon', 1),
    ('beauty', 'Barber', 'barber', 2),
    ('beauty', 'Nails and beauty', 'nails', 3),
    ('clothing', 'Tailoring', 'tailoring', 1),
    ('clothing', 'Shoe repairs', 'shoe-repair', 2),
    ('home-services', 'Plumbing', 'plumbing', 1),
    ('home-services', 'Electrical', 'electrical', 2),
    ('home-services', 'Cleaning', 'cleaning', 3),
    ('motor', 'Car wash', 'car-wash', 1),
    ('motor', 'Mechanic', 'mechanic', 2),
    ('tech', 'Phone repairs', 'phone-repair', 1),
    ('tech', 'Printing and internet', 'printing', 2),
    ('other', 'Childcare', 'childcare', 1),
    ('other', 'Events and catering', 'events', 2)
) AS c (parent_slug, name, slug, sort_order)
JOIN categories p ON p.slug = c.parent_slug;
