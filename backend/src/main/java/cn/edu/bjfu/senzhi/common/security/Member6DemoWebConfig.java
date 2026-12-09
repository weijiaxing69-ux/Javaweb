package cn.edu.bjfu.senzhi.common.security;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@Profile("local & member6-demo")
public class Member6DemoWebConfig implements WebMvcConfigurer {
    private final Member6DemoCsrfInterceptor csrfInterceptor;

    public Member6DemoWebConfig(Member6DemoCsrfInterceptor csrfInterceptor) {
        this.csrfInterceptor = csrfInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(csrfInterceptor).addPathPatterns("/api/**");
    }
}
