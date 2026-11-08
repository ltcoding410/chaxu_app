package com.chaxu.catalog;

import java.util.ArrayList;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/** demo 模式不连接数据库，返回与数据库种子一致的静态目录。 */
@Service
@Profile("!mysql")
public class DemoCatalogService implements CatalogService {
    private record Base(long id, String name, String english, String description, long price,
                        String category, String tone, String tea, String badge) {}

    private static final List<Base> BASES = List.of(
        new Base(1, "茉莉白月光", "Jasmine milk tea", "横县茉莉 · 清甜鲜奶 · 轻盈花香", 1800,
            "原叶鲜奶茶", "jasmine", "#d9bd8f", "人气 NO.1"),
        new Base(2, "山野栀子青", "Gardenia milk tea", "栀子绿茶 · 牧场鲜奶 · 一口山野", 1800,
            "原叶鲜奶茶", "gardenia", "#c7cd9e", "当季新品"),
        new Base(3, "蜜桃乌龙", "Peach oolong tea", "白桃果肉 · 高山乌龙 · 鲜甜回甘", 2200,
            "清爽鲜果茶", "peach", "#e6ab83", null),
        new Base(4, "桂花慢乌龙", "Osmanthus oolong latte", "金桂花香 · 炭焙乌龙 · 醇厚奶香", 2000,
            "原叶鲜奶茶", "osmanthus", "#ba9265", null),
        new Base(5, "青提茉莉", "Grape jasmine tea", "鲜剥青提 · 茉莉茶底 · 清新有层次", 2400,
            "清爽鲜果茶", "grape", "#b9c585", "清爽之选"),
        new Base(6, "云雾知春", "Spring green tea", "高山原叶 · 现萃清茶 · 自然回甘", 1200,
            "轻盈纯茶", "spring", "#c7b678", null)
    );

    private static final List<Category> CATEGORIES = List.of(
        new Category(1, "原叶鲜奶茶"), new Category(2, "清爽鲜果茶"), new Category(3, "轻盈纯茶"));

    private static final List<Product> PRODUCTS = BASES.stream().map(DemoCatalogService::build).toList();

    private static Product build(Base base) {
        long variantBase = base.id() * 10;
        List<Variant> variants = List.of(
            new Variant(variantBase + 1, "标准杯", base.price()),
            new Variant(variantBase + 2, "加大杯", base.price() + 300));
        long optionBase = base.id() * 100;
        List<Option> options = new ArrayList<>();
        long id = optionBase;
        for (String name : List.of("正常冰", "少冰", "去冰", "热饮"))
            options.add(new Option(++id, "温度", name, 0));
        for (String name : List.of("标准糖", "五分糖", "三分糖", "不另加糖"))
            options.add(new Option(++id, "甜度", name, 0));
        options.add(new Option(++id, "加料", "不加料", 0));
        options.add(new Option(++id, "加料", "珍珠", 200));
        return new Product(base.id(), base.name(), base.english(), base.description(), base.price(),
            base.category(), base.tone(), base.tea(), base.badge(), true, variants, options);
    }

    @Override public List<Category> categories() { return CATEGORIES; }

    @Override public List<Product> products() { return PRODUCTS; }

    @Override public void setAvailable(long productId, boolean available) {
        throw new UnsupportedOperationException("演示模式不保存商品售卖状态");
    }
}
