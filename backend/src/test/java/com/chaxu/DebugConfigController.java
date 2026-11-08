package com.chaxu;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/debug")
public class DebugConfigController {

    @Value("${spring.datasource.url}")
    private String dbUrl;

    @Value("${spring.datasource.username}")
    private String dbUser;

    @GetMapping("/check")
    public Map<String, Object> checkConfig() {
        Map<String, Object> res = new HashMap<>();
        res.put("datasource.url", dbUrl);
        res.put("datasource.username", dbUser);
        return res;
    }
}
