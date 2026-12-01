-- 门店基础信息与坐标：坐标由后端用于计算用户到店距离，前端不参与计算。
CREATE TABLE stores (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(120) NOT NULL,
  address VARCHAR(255) NOT NULL,
  latitude DECIMAL(9,6) NOT NULL,
  longitude DECIMAL(9,6) NOT NULL,
  open_time VARCHAR(8) NOT NULL,
  close_time VARCHAR(8) NOT NULL,
  status VARCHAR(24) NOT NULL DEFAULT 'OPEN',
  sort_order INT NOT NULL DEFAULT 0,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CHECK(latitude BETWEEN -90 AND 90), CHECK(longitude BETWEEN -180 AND 180),
  INDEX idx_store_sort(sort_order)
) ENGINE=InnoDB;

-- 五家虚拟门店：均为上海地区坐标，sort_order 为无定位时的展示顺序。
INSERT INTO stores(id, name, address, latitude, longitude, open_time, close_time, status, sort_order) VALUES
 (1, '茶序 · 城市花园店', '上海市黄浦区西藏中路 268 号', 31.230416, 121.473701, '10:00', '22:00', 'OPEN', 1),
 (2, '茶序 · 静安寺店', '上海市静安区南京西路 1618 号', 31.223188, 121.445369, '09:30', '22:00', 'OPEN', 2),
 (3, '茶序 · 徐家汇店', '上海市徐汇区虹桥路 1 号', 31.195100, 121.436400, '10:00', '23:00', 'OPEN', 3),
 (4, '茶序 · 陆家嘴店', '上海市浦东新区世纪大道 8 号', 31.239700, 121.499800, '10:00', '22:30', 'OPEN', 4),
 (5, '茶序 · 中山公园店', '上海市长宁区长宁路 1018 号', 31.222600, 121.418000, '10:00', '21:30', 'OPEN', 5);
