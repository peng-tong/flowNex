package com.flownex;

import com.flownex.auth.application.BootstrapAdminProperties;
import com.flownex.order.application.OrderImportProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({
        BootstrapAdminProperties.class,
        OrderImportProperties.class
})
public class FlowNexApplication {

    public static void main(String[] args) {
        SpringApplication.run(FlowNexApplication.class, args);
    }
}
