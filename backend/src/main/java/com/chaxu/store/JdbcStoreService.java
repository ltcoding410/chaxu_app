package com.chaxu.store;

import java.util.Comparator;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class JdbcStoreService implements StoreService {
    /** 地球平均半径（米），用于 Haversine 距离。 */
    private static final double EARTH_RADIUS_METERS = 6_371_000;

    private final JdbcTemplate jdbc;

    public JdbcStoreService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public List<Store> stores(Double latitude, Double longitude) {
        List<Store> stores = jdbc.query("""
                SELECT id, name, address, latitude, longitude, open_time, close_time, status
                FROM stores
                ORDER BY sort_order, id
                """,
            (rs, row) -> new Store(rs.getLong("id"), rs.getString("name"), rs.getString("address"),
                rs.getDouble("latitude"), rs.getDouble("longitude"), rs.getString("open_time"),
                rs.getString("close_time"), rs.getString("status"), null));
        if (latitude == null || longitude == null) return stores;
        return stores.stream()
            .map(store -> new Store(store.id(), store.name(), store.address(), store.latitude(),
                store.longitude(), store.openTime(), store.closeTime(), store.status(),
                distanceMeters(latitude, longitude, store.latitude(), store.longitude())))
            .sorted(Comparator.comparingLong(Store::distanceMeters))
            .toList();
    }

    /** Haversine：返回用户到门店的球面距离，四舍五入到米。 */
    static long distanceMeters(double fromLatitude, double fromLongitude, double toLatitude, double toLongitude) {
        double latitudeDelta = Math.toRadians(toLatitude - fromLatitude);
        double longitudeDelta = Math.toRadians(toLongitude - fromLongitude);
        double a = Math.pow(Math.sin(latitudeDelta / 2), 2)
            + Math.cos(Math.toRadians(fromLatitude)) * Math.cos(Math.toRadians(toLatitude))
            * Math.pow(Math.sin(longitudeDelta / 2), 2);
        return Math.round(2 * EARTH_RADIUS_METERS * Math.asin(Math.sqrt(a)));
    }
}
