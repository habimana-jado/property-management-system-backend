package rw.afriteck.pms.web.pos;

import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import rw.afriteck.pms.pos.dtos.ImageStreamResult;
import rw.afriteck.pms.pos.security.PosPermissions;
import rw.afriteck.pms.pos.service.POSProductService;

import java.time.Duration;
import java.util.UUID;

/**
 * Product pictures for the selling and setup screens. The stored value is a path on the server, which never reaches the
 * browser: the page asks for the picture by product id and the service checks the branch.
 */
@Controller
@RequiredArgsConstructor
class ProductImageController {

    private final POSProductService products;

    @GetMapping("/pos/products/{id}/image")
    @PreAuthorize(PosPermissions.Has.CATALOG_VIEW)
    ResponseEntity<Resource> image(@PathVariable UUID id) {
        ImageStreamResult image = products.getImageStream(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(10)).cachePrivate())
                .body(image.resource());
    }
}
