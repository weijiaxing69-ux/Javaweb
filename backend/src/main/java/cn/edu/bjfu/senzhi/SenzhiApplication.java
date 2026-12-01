package cn.edu.bjfu.senzhi;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.ServletComponentScan;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;

@SpringBootApplication
@ServletComponentScan
public class SenzhiApplication extends SpringBootServletInitializer {
    public static void main(String[] args) throws IOException {
        // Work around the Unix-domain socket temp-path failure observed on this PC.
        if (System.getProperty("os.name", "").startsWith("Windows")
                && System.getProperty("jdk.net.unixdomain.tmpdir") == null) {
            Path temp = Path.of(System.getProperty("user.dir"), "runtime", "socket-temp");
            Files.createDirectories(temp);
            System.setProperty("jdk.net.unixdomain.tmpdir", temp.toAbsolutePath().toString());
        }
        SpringApplication.run(SenzhiApplication.class, args);
    }
    @Override
    protected SpringApplicationBuilder configure(SpringApplicationBuilder builder) {
        return builder.sources(SenzhiApplication.class);
    }
}
