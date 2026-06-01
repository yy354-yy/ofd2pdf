package com.example.ofd.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.info.License;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "OFD Converter Service API",
                version = "1.2.0",
                description = "基于 OFDRW 的 OFD/PDF/图片/HTML/SVG/TXT 转换、批量转换与 OFD 信息读取服务。",
                contact = @Contact(name = "OFD Converter Service"),
                license = @License(name = "Apache-2.0")
        )
)
public class OpenApiConfig {
}
