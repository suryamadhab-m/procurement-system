package com.vidzai.procurement.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI procurementOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Enterprise Procurement System API")
                .version("0.1.0")
                .description("Supplier master data, requisition approval workflow, purchase orders, "
                        + "analytics and reporting. Infosys Springboard x Vidzai Digital."));
    }
}
