package com.tigtech.misslaura.shared.storage;

import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImageFormatTest {

    @Test
    void recognisesImagesByTheirFirstBytes() {
        assertThat(ImageFormat.detect("RIFF0000WEBPVP8 ".getBytes(StandardCharsets.US_ASCII))).isEqualTo(ImageFormat.WEBP);
        assertThat(ImageFormat.detect(new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0d, 0x0a, 0x1a, 0x0a})).isEqualTo(ImageFormat.PNG);
        assertThat(ImageFormat.detect(new byte[]{(byte) 0xff, (byte) 0xd8, (byte) 0xff, 0})).isEqualTo(ImageFormat.JPEG);
    }

    @Test
    void refusesAnythingElse() {
        assertThatThrownBy(() -> ImageFormat.detect("<svg onload=alert(1)>".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(ApplicationException.class);
        assertThatThrownBy(() -> ImageFormat.detect(new byte[0])).isInstanceOf(ApplicationException.class);
        assertThatThrownBy(() -> ImageFormat.detect(new byte[ImageFormat.MAX_BYTES + 1])).isInstanceOf(ApplicationException.class);
    }
}
