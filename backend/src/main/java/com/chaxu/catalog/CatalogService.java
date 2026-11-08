package com.chaxu.catalog;

import java.util.List;

/** 商品目录读取契约：demo 返回静态样例，mysql 从数据库读取。 */
public interface CatalogService {
    record Category(long id, String name) {}

    record Variant(long id, String name, long price) {}

    record Option(long id, String group, String name, long price) {}

    record Product(long id, String name, String english, String description, long price, String category,
                   String tone, String tea, String badge, boolean available,
                   List<Variant> variants, List<Option> options) {}

    List<Category> categories();

    List<Product> products();

    void setAvailable(long productId, boolean available);
}
