package com.chaxu.store;

import java.util.List;

/** 门店读取契约：距离由服务端根据用户坐标计算，调用方不传距离。 */
public interface StoreService {
    record Store(long id, String name, String address, double latitude, double longitude,
                 String openTime, String closeTime, String status, Long distanceMeters) {}

    /** 未传坐标时按预设顺序返回，distanceMeters 为 null。 */
    List<Store> stores(Double latitude, Double longitude);
}
