package com.tigtech.misslaura.shared.infrastructure.storage;

import com.tigtech.misslaura.shared.domain.ApplicationException;
import com.tigtech.misslaura.shared.storage.ImageKind;
import com.tigtech.misslaura.shared.storage.ImageStore;
import com.tigtech.misslaura.shared.tenancy.TenantContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/images")
@Tag(name = "Owner: images")
public class OwnerImageController {

    private final ImageStore images;

    public OwnerImageController(ImageStore images) {
        this.images = images;
    }

    public record UploadedImage(String url) {
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload an image of the business (logo, cover or service photo) and get its public address",
            description = "JPG, PNG or WebP, 3 MB at most. Nothing changes until the address is saved where it is used.")
    public UploadedImage upload(@RequestParam("kind") String kind, @RequestParam("file") MultipartFile file) throws IOException {
        ImageKind imageKind = ImageKind.parse(kind);
        UUID tenant = TenantContext.business().orElseThrow(() -> ApplicationException.forbidden("No business."));
        return new UploadedImage(images.store(tenant, imageKind.fileName(), file.getContentType(), file.getBytes()));
    }
}
