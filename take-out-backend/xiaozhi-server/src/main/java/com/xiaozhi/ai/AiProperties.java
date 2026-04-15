package com.xiaozhi.ai;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "xiaozhi.ai")
public class AiProperties {

    private String apiKey = "";
    private String baseUrl = "";
    private String model = "qwen-plus";
}
