package com.mycash.config;

import java.sql.Connection;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration
public class DataSourceStartupLogger {

    private static final Logger log = LoggerFactory.getLogger(DataSourceStartupLogger.class);

    /** 启动时打印当前 JDBC URL，避免「以为连 MySQL 实际在用 H2」的错觉 */
    @Bean
    ApplicationRunner logActiveDataSource(Environment env, DataSource dataSource) {
        return args -> {
            try (Connection c = dataSource.getConnection()) {
                String url = c.getMetaData().getURL();
                log.info(
                        "MyCash 数据源：profiles=[{}]，JDBC={}",
                        String.join(", ", env.getActiveProfiles()),
                        url);
            }
        };
    }
}
