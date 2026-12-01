package cn.edu.bjfu.senzhi.modules.recognition.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import org.junit.jupiter.api.Test;

class MediaTypeDetectorTest {

    private final MediaTypeDetector detector = new MediaTypeDetector();

    @Test
    void acceptsSupportedImageAndAudioSignatures() {
        assertThat(detector.detect("tree.jpg", bytes(0xFF, 0xD8, 0xFF, 0xE0)).mimeType())
                .isEqualTo("image/jpeg");
        assertThat(detector.detect("tree.png", bytes(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)).mimeType())
                .isEqualTo("image/png");
        assertThat(detector.detect("bird.mp3", "ID3\u0004".getBytes()).mediaType())
                .isEqualTo("AUDIO");
        assertThat(detector.detect("bird.wav", "RIFF0000WAVE".getBytes()).mimeType())
                .isEqualTo("audio/wav");
    }

    @Test
    void rejectsFileWhoseExtensionContradictsContent() {
        assertThatThrownBy(() -> detector.detect(
                "renamed.mp3", bytes(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).getStatus().value()).isEqualTo(415));
    }

    @Test
    void rejectsUnknownContent() {
        assertThatThrownBy(() -> detector.detect("notes.txt", "plain text".getBytes()))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).getCode()).isEqualTo("UNSUPPORTED_MEDIA_TYPE"));
    }

    private byte[] bytes(int... values) {
        byte[] result = new byte[values.length];
        for (int index = 0; index < values.length; index++) {
            result[index] = (byte) values[index];
        }
        return result;
    }
}
