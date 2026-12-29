package com.group1.carecenter.config;

import com.group1.carecenter.operations.CareService;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
@Profile("demo")
public class DemoData {
    @Bean ApplicationRunner seed(CareService care, JdbcTemplate db) {
        return args -> {
            if (db.queryForObject("SELECT COUNT(*) FROM cc_resident", Integer.class) != 0 ||
                db.queryForObject("SELECT COUNT(*) FROM cc_bed", Integer.class) != 0) return;
            long first = care.createResident("演示住户甲", 2, "demo");
            care.createResident("演示住户乙", 1, "demo");
            long bed = care.createBed("A-101", "demo");
            care.createBed("A-102", "demo");
            care.admit(first, bed, "demo");
            care.addRecord(first, "完成日常巡视（演示数据）", "demo");
        };
    }
}
