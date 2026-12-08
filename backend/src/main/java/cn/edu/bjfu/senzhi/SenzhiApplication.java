package cn.edu.bjfu.senzhi;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.ServletComponentScan;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;

/**
 * 森知后端启动类。
 *
 * <p>@SpringBootApplication 开启自动配置和组件扫描；
 * @ServletComponentScan 让 teaching.servlet 包中的原生 Servlet 也能被注册。
 * 继承 SpringBootServletInitializer 是为了支持打成 WAR 后部署到外部 Tomcat。</p>
 */
@SpringBootApplication
@ServletComponentScan
public class SenzhiApplication extends SpringBootServletInitializer {
    public static void main(String[] args) throws IOException {
        // 本机 Windows 下 Unix-domain socket 临时目录偶发不可用，显式指向项目 runtime 目录。
        if (System.getProperty("os.name", "").startsWith("Windows")
                && System.getProperty("jdk.net.unixdomain.tmpdir") == null) {
            Path temp = Path.of(System.getProperty("user.dir"), "runtime", "socket-temp");
            Files.createDirectories(temp);
            System.setProperty("jdk.net.unixdomain.tmpdir", temp.toAbsolutePath().toString());
        }
        SpringApplication.run(SenzhiApplication.class, args);
    }
    /**
     * WAR 部署时由外部 Tomcat 调用，告诉 Spring Boot 以哪个类为配置源。
     * 内嵌 Tomcat 启动时走 main 方法，不会执行这里。
     */
    @Override
    protected SpringApplicationBuilder configure(SpringApplicationBuilder builder) {
        return builder.sources(SenzhiApplication.class);
    }
}
