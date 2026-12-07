package vn.iotstar.controller.web;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import vn.iotstar.exception.StorageException;
import vn.iotstar.service.IStorageService;

@Controller
public class ImageController {

    private final IStorageService storageService;

    @Autowired
    public ImageController(IStorageService storageService) {
        this.storageService = storageService;
    }

    @GetMapping("/admin/categories/images/{filename:.+}")
    public ResponseEntity<Resource> serveCategoryImage(@PathVariable String filename) {
        return serveImage(filename);
    }

    @GetMapping("/admin/products/images/{filename:.+}")
    public ResponseEntity<Resource> serveProductImage(@PathVariable String filename) {
        return serveImage(filename);
    }

    private ResponseEntity<Resource> serveImage(String filename) {
        if (filename == null || filename.isBlank()
                || filename.contains("..")
                || filename.contains("/")
                || filename.contains("\\")
                || filename.indexOf('\0') >= 0) {
            return ResponseEntity.notFound().build();
        }
        try {
            Resource resource = storageService.loadAsResource(filename);
            if (resource == null || !resource.exists() || !resource.isReadable()) {
                return ResponseEntity.notFound().build();
            }
            MediaType mediaType = MediaTypeFactory.getMediaType(resource)
                    .orElse(MediaType.APPLICATION_OCTET_STREAM);
            String safeName = (resource.getFilename() != null ? resource.getFilename() : filename)
                    .replace("\"", "");
            return ResponseEntity.ok()
                    .contentType(mediaType)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + safeName + "\"")
                    .body(resource);
        } catch (StorageException ex) {
            return ResponseEntity.notFound().build();
        }
    }
}
