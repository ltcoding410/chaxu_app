-- 商品展示字段：保留原有界面视觉，并由服务端返回。
ALTER TABLE products
  ADD COLUMN english_name VARCHAR(120) NULL,
  ADD COLUMN tone VARCHAR(24) NULL,
  ADD COLUMN tea_color VARCHAR(16) NULL,
  ADD COLUMN badge VARCHAR(40) NULL;

UPDATE products SET english_name = 'Jasmine milk tea', tone = 'jasmine', tea_color = '#d9bd8f', badge = '人气 NO.1' WHERE id = 1;
UPDATE products SET english_name = 'Gardenia milk tea', tone = 'gardenia', tea_color = '#c7cd9e', badge = '当季新品' WHERE id = 2;
UPDATE products SET english_name = 'Peach oolong tea', tone = 'peach', tea_color = '#e6ab83', badge = NULL WHERE id = 3;
UPDATE products SET english_name = 'Osmanthus oolong latte', tone = 'osmanthus', tea_color = '#ba9265', badge = NULL WHERE id = 4;
UPDATE products SET english_name = 'Grape jasmine tea', tone = 'grape', tea_color = '#b9c585', badge = '清爽之选' WHERE id = 5;
UPDATE products SET english_name = 'Spring green tea', tone = 'spring', tea_color = '#c7b678', badge = NULL WHERE id = 6;

-- 仅用于本地演示的店员账号：staff_demo / Staff123!，生产环境请删除或停用。
INSERT INTO users(username, display_name, password_hash, enabled)
SELECT 'staff_demo', '演示店员', '$2a$10$Ife2GUt7Y.Kkcum9eyxf2OjuZaRn9r1WW3lW7BnHP/.Q4VLDmSJ66', TRUE
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'staff_demo');

INSERT INTO user_roles(user_id, role_id)
SELECT u.id, r.id FROM users u JOIN roles r ON r.code = 'STAFF'
WHERE u.username = 'staff_demo'
  AND u.password_hash = '$2a$10$Ife2GUt7Y.Kkcum9eyxf2OjuZaRn9r1WW3lW7BnHP/.Q4VLDmSJ66'
  AND NOT EXISTS (SELECT 1 FROM user_roles ur WHERE ur.user_id = u.id AND ur.role_id = r.id);

INSERT INTO member_accounts(user_id, points)
SELECT u.id, 0 FROM users u
WHERE u.username = 'staff_demo'
  AND u.password_hash = '$2a$10$Ife2GUt7Y.Kkcum9eyxf2OjuZaRn9r1WW3lW7BnHP/.Q4VLDmSJ66'
  AND NOT EXISTS (SELECT 1 FROM member_accounts m WHERE m.user_id = u.id);
