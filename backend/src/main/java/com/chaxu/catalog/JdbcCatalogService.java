package com.chaxu.catalog;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class JdbcCatalogService implements CatalogService {
    private final JdbcTemplate jdbc;

    public JdbcCatalogService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public List<Category> categories() {
        return jdbc.query("SELECT id, name FROM categories ORDER BY sort_order, id",
            (rs, row) -> new Category(rs.getLong("id"), rs.getString("name")));
    }

    @Override
    public List<Product> products() {
        Map<Long, List<Variant>> variants = new HashMap<>();
        jdbc.query("SELECT id, product_id, name, price_cents FROM product_variants WHERE available = TRUE ORDER BY id",
            rs -> {
                variants.computeIfAbsent(rs.getLong("product_id"), key -> new ArrayList<>())
                    .add(new Variant(rs.getLong("id"), rs.getString("name"), rs.getLong("price_cents")));
            });
        Map<Long, List<Option>> options = new HashMap<>();
        jdbc.query("SELECT id, product_id, group_name, name, price_cents FROM product_options ORDER BY id",
            rs -> {
                options.computeIfAbsent(rs.getLong("product_id"), key -> new ArrayList<>())
                    .add(new Option(rs.getLong("id"), rs.getString("group_name"), rs.getString("name"),
                        rs.getLong("price_cents")));
            });
        return jdbc.query("""
                SELECT p.id, p.name, p.english_name, p.description, p.tone, p.tea_color, p.badge,
                       p.status, c.name AS category
                FROM products p JOIN categories c ON c.id = p.category_id
                ORDER BY p.sort_order, p.id
                """,
            (rs, row) -> {
                long id = rs.getLong("id");
                List<Variant> productVariants = variants.getOrDefault(id, List.of());
                long price = productVariants.stream().mapToLong(Variant::price).min().orElse(0L);
                return new Product(id, rs.getString("name"), rs.getString("english_name"),
                    rs.getString("description"), price, rs.getString("category"), rs.getString("tone"),
                    rs.getString("tea_color"), rs.getString("badge"), "ON_SALE".equals(rs.getString("status")),
                    productVariants, options.getOrDefault(id, List.of()));
            });
    }

    @Override
    public void setAvailable(long productId, boolean available) {
        int updated = jdbc.update("UPDATE products SET status = ? WHERE id = ?",
            available ? "ON_SALE" : "SOLD_OUT", productId);
        if (updated == 0) throw new java.util.NoSuchElementException("商品不存在");
    }

    @Override
    public int setAllAvailable(boolean available) {
        return jdbc.update("UPDATE products SET status = ?", available ? "ON_SALE" : "SOLD_OUT");
    }
}
