package com.chaxu.store;

import com.chaxu.common.ApiResponse;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** 门店选择：公开接口，按用户坐标计算距离并由近到远排序。 */
@RestController
public class StoreController {
    private final StoreService stores;

    public StoreController(StoreService stores) { this.stores = stores; }

    @GetMapping("/api/stores")
    public ApiResponse<List<StoreService.Store>> list(
            @RequestParam(required = false) Double latitude,
            @RequestParam(required = false) Double longitude) {
        if ((latitude == null) != (longitude == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "latitude 与 longitude 需同时提供");
        }
        if (latitude != null && (latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "latitude 需在 -90~90，longitude 需在 -180~180");
        }
        return ApiResponse.ok(stores.stores(latitude, longitude));
    }
}
