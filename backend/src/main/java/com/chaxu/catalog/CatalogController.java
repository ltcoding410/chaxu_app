package com.chaxu.catalog;

import com.chaxu.common.ApiResponse;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 商品目录：公开接口，包含规格与可选项，价格单位分。 */
@RestController
public class CatalogController {
    private final CatalogService catalog;

    public CatalogController(CatalogService catalog) { this.catalog = catalog; }

    @GetMapping("/api/products")
    public ApiResponse<List<CatalogService.Product>> products() {
        return ApiResponse.ok(catalog.products());
    }

    @GetMapping("/api/categories")
    public ApiResponse<List<CatalogService.Category>> categories() {
        return ApiResponse.ok(catalog.categories());
    }
}
