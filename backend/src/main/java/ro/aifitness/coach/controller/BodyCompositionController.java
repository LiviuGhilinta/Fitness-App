package ro.aifitness.coach.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import ro.aifitness.coach.dto.BodyCompositionEstimateDto;
import ro.aifitness.coach.service.BodyCompositionService;

@RestController
@RequestMapping("/api/body-composition")
public class BodyCompositionController {
    private static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024;
    private static final long MAX_IMAGE_PIXELS = 24_000_000;
    private final BodyCompositionService estimates;

    public BodyCompositionController(BodyCompositionService estimates) {
        this.estimates = estimates;
    }

    @PostMapping(value = "/estimate", consumes = MediaType.IMAGE_JPEG_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BodyCompositionEstimateDto> estimate(@AuthenticationPrincipal Jwt jwt,
            HttpServletRequest request) throws IOException {
        byte[] image = request.getInputStream().readNBytes(MAX_IMAGE_BYTES + 1);
        try {
            if (image.length > MAX_IMAGE_BYTES) {
                throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Fotografia depășește limita de 5 MB.");
            }
            validateJpeg(image);
            BodyCompositionEstimateDto result = estimates.estimate(jwt.getSubject(), image);
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result);
        } finally {
            Arrays.fill(image, (byte) 0);
        }
    }

    private static void validateJpeg(byte[] image) {
        String invalidImage = "Trimite o fotografie JPEG validă.";
        if (image.length < 4 || image[image.length - 2] != (byte) 0xff || image[image.length - 1] != (byte) 0xd9) {
            throw new IllegalArgumentException(invalidImage);
        }
        var reader = ImageIO.getImageReadersByFormatName("JPEG").next();
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(image))) {
            reader.setInput(input, true, true);
            int width = reader.getWidth(0);
            int height = reader.getHeight(0);
            if ((long) width * height > MAX_IMAGE_PIXELS) {
                throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Rezoluția fotografiei este prea mare.");
            }
            var params = reader.getDefaultReadParam();
            int sample = Math.max(1, (Math.max(width, height) + 511) / 512);
            params.setSourceSubsampling(sample, sample, 0, 0);
            reader.addIIOReadWarningListener((source, warning) -> { throw new IllegalArgumentException(invalidImage); });
            reader.read(0, params).flush();
        } catch (IOException e) {
            throw new IllegalArgumentException(invalidImage, e);
        } finally {
            reader.dispose();
        }
    }
}
