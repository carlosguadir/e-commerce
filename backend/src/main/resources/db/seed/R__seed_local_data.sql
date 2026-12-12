-- Local/QA only. Passwords: Admin12345! and User12345! (BCrypt cost 12).
INSERT INTO users (name, email, password_hash, role, must_change_password, failed_login_attempts, privacy_consent_at, created_at, updated_at)
VALUES
    ('Blossom Admin', 'admin@blossom.local', '$2a$12$8moamuPax8NCtBgd8NkYdOvXqIytGsThUyyVqK5p3v1ORPPJZ6yDy', 'ADMIN', FALSE, 0, NOW(), NOW(), NOW()),
    ('Demo User', 'user@blossom.local', '$2a$12$hbru3b3M.jOruv8AsI1.qONqzRpQAnPKOLSnYMg.bvIQJNAEopEdm', 'USER', FALSE, 0, NOW(), NOW(), NOW())
ON CONFLICT DO NOTHING;

DO $$
BEGIN
    -- Serialize concurrent seed runs (for example, two Lambda cold starts).
    PERFORM pg_advisory_xact_lock(734221);

    IF NOT EXISTS (SELECT 1 FROM products) THEN
        INSERT INTO products (type, name, description, price, stock, category, image_url, active, weight_kg, download_url, version, created_at, updated_at)
        VALUES
            ('PHYSICAL', 'Wireless Headphones', 'Over-ear wireless headphones with noise cancellation.', 129.99, 25, 'electronics', NULL, TRUE, 0.35, NULL, 0, NOW(), NOW()),
            ('PHYSICAL', 'Mechanical Keyboard', 'Compact mechanical keyboard with tactile switches.', 89.50, 40, 'electronics', NULL, TRUE, 0.90, NULL, 0, NOW(), NOW()),
            ('PHYSICAL', 'Smart Watch', 'Fitness tracking smart watch with five-day battery.', 199.00, 15, 'electronics', NULL, TRUE, 0.05, NULL, 0, NOW(), NOW()),
            ('PHYSICAL', 'The Pragmatic Programmer', 'Classic guide to pragmatic software craftsmanship.', 39.95, 60, 'books', NULL, TRUE, 0.80, NULL, 0, NOW(), NOW()),
            ('PHYSICAL', 'Clean Code', 'Principles and practices for writing readable software.', 42.00, 45, 'books', NULL, TRUE, 0.75, NULL, 0, NOW(), NOW()),
            ('PHYSICAL', 'Design Patterns', 'Reusable solutions for common object-oriented design problems.', 54.99, 20, 'books', NULL, TRUE, 1.10, NULL, 0, NOW(), NOW()),
            ('PHYSICAL', 'Ceramic Coffee Mug', 'Handmade ceramic mug for hot drinks.', 14.50, 100, 'home', NULL, TRUE, 0.30, NULL, 0, NOW(), NOW()),
            ('PHYSICAL', 'Desk Lamp', 'Adjustable LED desk lamp with three light temperatures.', 34.90, 35, 'home', NULL, TRUE, 0.60, NULL, 0, NOW(), NOW()),
            ('PHYSICAL', 'Yoga Mat', 'Non-slip yoga mat with carrying strap.', 29.99, 50, 'sports', NULL, TRUE, 1.20, NULL, 0, NOW(), NOW()),
            ('PHYSICAL', 'Stainless Bottle', 'Insulated stainless steel water bottle.', 24.00, 80, 'sports', NULL, TRUE, 0.45, NULL, 0, NOW(), NOW()),
            ('PHYSICAL', 'Java Concurrency in Practice', 'Deep guide to concurrency on the Java platform.', 49.99, 12, 'books', NULL, TRUE, 0.85, NULL, 0, NOW(), NOW()),
            ('DIGITAL', 'Spring Boot in Action', 'Practical guide to building Spring Boot applications.', 31.99, 999, 'books', NULL, TRUE, NULL, 'https://example.com/downloads/spring-boot-in-action.pdf', 0, NOW(), NOW()),
            ('DIGITAL', 'TypeScript Deep Dive', 'Open guide to TypeScript language features.', 19.99, 999, 'books', NULL, TRUE, NULL, 'https://example.com/downloads/typescript-deep-dive.pdf', 0, NOW(), NOW()),
            ('DIGITAL', 'Focus Music Pack', 'Royalty-free music pack for focused work sessions.', 12.49, 999, 'audio', NULL, TRUE, NULL, 'https://example.com/downloads/focus-music-pack.zip', 0, NOW(), NOW()),
            ('DIGITAL', 'UI Design Templates', 'Editable UI templates for product prototypes.', 24.99, 999, 'design', NULL, TRUE, NULL, 'https://example.com/downloads/ui-design-templates.zip', 0, NOW(), NOW());
    END IF;
END $$;
