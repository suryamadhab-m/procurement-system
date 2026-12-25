package com.vidzai.procurement.config;

import com.vidzai.procurement.security.CurrentUser;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    static {
        // Swagger should not ask for @CurrentUser: it comes from the token
        SpringDocUtils.getConfig().addAnnotationsToIgnore(CurrentUser.class);
    }

    @Bean
    public OpenAPI procurementOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Enterprise Procurement System API")
                        .version("1.0.0")
                        .description("Supplier master data, requisition approval workflow, purchase orders, "
                                + "analytics and reporting. Infosys Springboard x Vidzai Digital. "
                                + "Sign in with POST /api/auth/login, then click Authorize and paste the token."))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}