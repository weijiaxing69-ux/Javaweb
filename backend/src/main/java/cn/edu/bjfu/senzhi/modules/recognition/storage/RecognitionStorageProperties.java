package cn.edu.bjfu.senzhi.modules.recognition.storage;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;

@Component
@ConfigurationProperties(prefix = "senzhi.storage")
public class RecognitionStorageProperties {

    private Path root = Path.of("./runtime/uploads");
    private DataSize maxFileSize = DataSize.ofMegabytes(20);

    public Path getRoot() {
        return root;
    }

    public void setRoot(Path root) {
        this.root = root;
    }

    public DataSize getMaxFileSize() {
        return maxFileSize;
    }

    public void setMaxFileSize(DataSize maxFileSize) {
        this.maxFileSize = maxFileSize;
    }
}
