package com.xiaozhi.config;

import com.xiaozhi.interceptor.JwtTokenAdminInterceptor;
import com.xiaozhi.interceptor.JwtTokenUserInterceptor;
import com.xiaozhi.json.JacksonObjectMapper;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurationSupport;
import springfox.documentation.builders.ApiInfoBuilder;
import springfox.documentation.builders.PathSelectors;
import springfox.documentation.builders.RequestHandlerSelectors;
import springfox.documentation.service.ApiInfo;
import springfox.documentation.spi.DocumentationType;
import springfox.documentation.spring.web.plugins.Docket;

/**
 * 配置类，注册web层相关组件
     */
@Configuration
@Slf4j
public class WebMvcConfiguration extends WebMvcConfigurationSupport {

    @Autowired
    private JwtTokenAdminInterceptor jwtTokenAdminInterceptor;

    @Autowired
    private JwtTokenUserInterceptor jwtTokenUserInterceptor;

    @Autowired
    private MappingJackson2HttpMessageConverter mappingJackson2HttpMessageConverter;

    /**
     * 注册自定义拦截器
     *
     */
    @Autowired
    private com.xiaozhi.multishop.ShopScopeInterceptor shopScopeInterceptor;

    protected void addInterceptors(InterceptorRegistry registry) {
        log.info("开始注册自定义拦截器...");
        registry
            .addInterceptor(jwtTokenAdminInterceptor)
            .addPathPatterns("/admin/**")
            .excludePathPatterns("/admin/employee/login");
        registry
            .addInterceptor(jwtTokenUserInterceptor)
            .addPathPatterns("/user/**")
            .excludePathPatterns("/user/user/login");
        registry
            .addInterceptor(shopScopeInterceptor)
            .addPathPatterns("/admin/**", "/user/**")
            .excludePathPatterns("/admin/employee/login", "/user/user/login");
    }

    /**
     * 通过knife4j生成接口文档
     */
    @Bean
    @org.springframework.context.annotation.Profile("!prod")
    public Docket docket1() {
        ApiInfo apiInfo = new ApiInfoBuilder()
            .title("小智外卖项目接口文档")
            .version("2.0")
            .description("小智外卖项目接口文档")
            .build();
        Docket docket = new Docket(DocumentationType.SWAGGER_2)
            .groupName("管理端接口")
            .apiInfo(apiInfo)
            .select()
            .apis(RequestHandlerSelectors.basePackage("com.xiaozhi.controller.admin"))
            .paths(PathSelectors.any())
            .build();
        return docket;
    }

    @Bean
    @org.springframework.context.annotation.Profile("!prod")
    public Docket docket2() {
        ApiInfo apiInfo = new ApiInfoBuilder()
            .title("小智外卖项目接口文档")
            .version("2.0")
            .description("小智外卖项目接口文档")
            .build();
        Docket docket = new Docket(DocumentationType.SWAGGER_2)
            .groupName("用户端接口")
            .apiInfo(apiInfo)
            .select()
            .apis(RequestHandlerSelectors.basePackage("com.xiaozhi.controller.user"))
            .paths(PathSelectors.any())
            .build();
        return docket;
    }

    public Docket docket() {
        ApiInfo apiInfo = new ApiInfoBuilder()
            .title("小智外卖项目接口文档")
            .version("2.0")
            .description("小智外卖项目接口文档")
            .build();
        Docket docket = new Docket(DocumentationType.SWAGGER_2)
            .apiInfo(apiInfo)
            .select()
            .apis(RequestHandlerSelectors.basePackage("com.xiaozhi.controller"))
            .paths(PathSelectors.any())
            .build();
        return docket;
    }

    /**
     * 设置静态资源映射
     */
    @org.springframework.beans.factory.annotation.Value("${xiaozhi.upload-dir:${user.dir}/uploads}")
    private String uploadDir;

    protected void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry
            .addResourceHandler("/media/**")
            .addResourceLocations(
                java.nio.file.Paths.get(uploadDir).toAbsolutePath().toUri().toString() + "/"
            );
        registry
            .addResourceHandler("/doc.html")
            .addResourceLocations("classpath:/META-INF/resources/");
        registry
            .addResourceHandler("/webjars/**")
            .addResourceLocations("classpath:/META-INF/resources/webjars/");
    }

    /**
     * 注册自定义消息转换器
     */
    protected void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
        log.info("开始注册自定义消息转换器...");
        MappingJackson2HttpMessageConverter converter = new MappingJackson2HttpMessageConverter();
        converter.setObjectMapper(new JacksonObjectMapper());
        converters.add(0, converter);
    }
}
