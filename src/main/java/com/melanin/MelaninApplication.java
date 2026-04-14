package com.melanin;

import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.servlet.ServletComponentScan;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * @author Atanycosts
 */
@Slf4j
@ServletComponentScan
@EnableAsync
@EnableScheduling
@EnableTransactionManagement
@MapperScan("com.melanin.mapper")
@SpringBootApplication
public class MelaninApplication {

    public static void main(String[] args) {
        SpringApplication.run(MelaninApplication.class, args);
        log.info("启动成功");
    }

}
