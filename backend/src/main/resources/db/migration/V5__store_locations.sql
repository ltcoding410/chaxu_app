-- 门店基础信息与坐标：坐标由后端用于计算用户到店距离，前端不参与计算。
CREATE TABLE stores (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(120) NOT NULL,
  address VARCHAR(255) NOT NULL,
  latitude DECIMAL(9,6) NOT NULL,
  longitude DECIMAL(9,6) NOT NULL,
  open_time VARCHAR(8) NOT NULL,
  close_tie VARCHAR(8) NOT NULL,
  status VARCHAR(24) NOT NULL DEFAULT 'OPEN',
  sort_order INT NOT NULL DEFAULT 0,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CHECK(latitude BETWEEN -90 AND 90), CHECK(longitude BETWEEN -180 AND 180),
  INDEX idx_store_sort(sort_order)
) ENGINE=InnoDB;

-- 五家虚拟门店：均为上海地区坐标，sort_order 为无定位时的展示顺序。
9
