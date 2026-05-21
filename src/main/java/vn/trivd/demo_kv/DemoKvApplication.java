package vn.trivd.demo_kv;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import vn.trivd.demo_kv.config.PaymentProperties;

@SpringBootApplication
@EnableConfigurationProperties(PaymentProperties.class)
public class DemoKvApplication {

    public static void main(String[] args) {
        SpringApplication.run(DemoKvApplication.class, args);
    }
}
