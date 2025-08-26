package org.example.customerorderservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.web.config.EnableSpringDataWebSupport;

import java.time.ZoneId;
import java.util.TimeZone;

@SpringBootApplication
@EnableSpringDataWebSupport(pageSerializationMode = EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO)
public class CustomerOrderServiceApplication {
    /*
     * NOTE (for the tester):
     * On some environments (Windows / old tzdata) the JVM gives the zone "Europe/Kiev" by default.
     * PostgreSQL does not accept such an alias and crashes with:
     * FATAL: invalid value for parameter "TimeZone": "Europe/Kiev"
     * To make the launch deterministic in the IDE, via Maven, Docker and on CI,
     * we fix the JVM time zone BEFORE starting the Spring context.
     *
     * The options that were tried (init-sql for Flyway, options in the JDBC URL, Hikari connection-init-sql)
     * in this setup worked later / not everywhere. Setting the default TZ at the JVM level is a guaranteed way.
     *
     * If "Europe/Kyiv" is available in your environment, this block is harmless; we deliberately fix UTC.
     *
     * Alternative (if you want a local zone): TimeZone.setDefault(TimeZone.getTimeZone("Europe/Kyiv")).
     */
    static {
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of("UTC")));
    }

    public static void main(String[] args) {
        SpringApplication.run(CustomerOrderServiceApplication.class, args);
    }

}
