package vn.iotstar.controller.api;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.iotstar.entity.Category;
import vn.iotstar.entity.Product;
import vn.iotstar.model.Response;
import vn.iotstar.service.ICategoryService;
import vn.iotstar.service.IProductService;
import vn.iotstar.service.IStorageService;

import java.util.Date;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping(path = "/api/product")
public class ProductAPIController {

    private final IProductService productService;
    private final ICategoryService categoryService;
    private final IStorageService storageService;

    @Autowired
    public ProductAPIController(IProductService productService,
                                ICategoryService categoryService,
                                IStorageService storageService) {
        this.productService = productService;
        this.categoryService = categoryService;
        this.storageService = storageService;
    }

    @GetMapping
    public ResponseEntity<Response> getAllProduct() {
        return new ResponseEntity<>(new Response(true, "Thành công", productService.findAll()), HttpStatus.OK);
    }

    @PostMapping(path = "/getProduct")
    public ResponseEntity<Response> getProduct(@Validated @RequestParam("id") Long id) {
        Optional<Product> product = productService.findById(id);
        if (product.isPresent()) {
            return new ResponseEntity<>(new Response(true, "Thành công", product.get()), HttpStatus.OK);
        }
        return new ResponseEntity<>(new Response(false, "Thất bại", null), HttpStatus.NOT_FOUND);
    }

    @PostMapping(path = "/addProduct", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Response> addProduct(
            @Validated @RequestParam("productName") String productName,
            @RequestParam(value = "imageFile", required = false) MultipartFile imageFile,
            @Validated @RequestParam("unitPrice") double unitPrice,
            @RequestParam(value = "discount", required = false, defaultValue = "0") double discount,
            @RequestParam(value = "description", required = false, defaultValue = "") String description,
            @Validated @RequestParam("categoryId") Long categoryId,
            @Validated @RequestParam("quantity") int quantity,
            @RequestParam(value = "status", required = false, defaultValue = "1") short status) {

        if (!StringUtils.hasText(productName)) {
            return new ResponseEntity<>(
                    new Response(false, "Tên sản phẩm không được để trống", null),
                    HttpStatus.BAD_REQUEST);
        }
        String trimmedName = productName.trim();
        if (trimmedName.length() > 500) {
            return new ResponseEntity<>(
                    new Response(false, "Tên sản phẩm không được vượt quá 500 ký tự", null),
                    HttpStatus.BAD_REQUEST);
        }
        String normalizedDescription = description != null ? description : "";
        if (normalizedDescription.length() > 500) {
            return new ResponseEntity<>(
                    new Response(false, "Mô tả sản phẩm không được vượt quá 500 ký tự", null),
                    HttpStatus.BAD_REQUEST);
        }
        if (!Double.isFinite(unitPrice) || !Double.isFinite(discount)
                || unitPrice < 0 || quantity < 0 || discount < 0) {
            return new ResponseEntity<>(
                    new Response(false, "Giá, số lượng và giảm giá phải là số hợp lệ và không được âm", null),
                    HttpStatus.BAD_REQUEST);
        }

        Optional<Product> optProduct = productService.findByProductName(trimmedName);
        if (optProduct.isPresent()) {
            return new ResponseEntity<>(
                    new Response(false, "Product đã tồn tại trong hệ thống", optProduct.get()),
                    HttpStatus.BAD_REQUEST);
        }

        Optional<Category> optCategory = categoryService.findById(categoryId);
        if (optCategory.isEmpty()) {
            return new ResponseEntity<>(
                    new Response(false, "Không tìm thấy Category", null),
                    HttpStatus.BAD_REQUEST);
        }

        String filename = null;
        if (imageFile != null && !imageFile.isEmpty()) {
            filename = storageService.getSorageFilename(imageFile, UUID.randomUUID().toString());
            if (filename.length() > 200) {
                return new ResponseEntity<>(
                        new Response(false, "Tên tệp hình ảnh không được vượt quá 200 ký tự", null),
                        HttpStatus.BAD_REQUEST);
            }
        }

        Product product = new Product();
        product.setProductName(trimmedName);
        product.setUnitPrice(unitPrice);
        product.setDiscount(discount);
        product.setDescription(normalizedDescription);
        product.setQuantity(quantity);
        product.setStatus(status);
        product.setCategory(optCategory.get());
        product.setCreateDate(new Date());

        if (filename != null) {
            storageService.store(imageFile, filename);
            product.setImages(filename);
        }

        Product saved = productService.save(product);
        return new ResponseEntity<>(new Response(true, "Thêm Thành công", saved), HttpStatus.OK);
    }

    @PutMapping(path = "/updateProduct", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Response> updateProduct(
            @Validated @RequestParam("productId") Long productId,
            @Validated @RequestParam("productName") String productName,
            @RequestParam(value = "imageFile", required = false) MultipartFile imageFile,
            @Validated @RequestParam("unitPrice") double unitPrice,
            @RequestParam(value = "discount", required = false, defaultValue = "0") double discount,
            @RequestParam(value = "description", required = false, defaultValue = "") String description,
            @Validated @RequestParam("categoryId") Long categoryId,
            @Validated @RequestParam("quantity") int quantity,
            @RequestParam(value = "status", required = false, defaultValue = "1") short status) {

        Optional<Product> optProduct = productService.findById(productId);
        if (optProduct.isEmpty()) {
            return new ResponseEntity<>(
                    new Response(false, "Không tìm thấy Product", null),
                    HttpStatus.BAD_REQUEST);
        }

        if (!StringUtils.hasText(productName)) {
            return new ResponseEntity<>(
                    new Response(false, "Tên sản phẩm không được để trống", null),
                    HttpStatus.BAD_REQUEST);
        }
        String trimmedName = productName.trim();
        if (trimmedName.length() > 500) {
            return new ResponseEntity<>(
                    new Response(false, "Tên sản phẩm không được vượt quá 500 ký tự", null),
                    HttpStatus.BAD_REQUEST);
        }
        String normalizedDescription = description != null ? description : "";
        if (normalizedDescription.length() > 500) {
            return new ResponseEntity<>(
                    new Response(false, "Mô tả sản phẩm không được vượt quá 500 ký tự", null),
                    HttpStatus.BAD_REQUEST);
        }
        if (!Double.isFinite(unitPrice) || !Double.isFinite(discount)
                || unitPrice < 0 || quantity < 0 || discount < 0) {
            return new ResponseEntity<>(
                    new Response(false, "Giá, số lượng và giảm giá phải là số hợp lệ và không được âm", null),
                    HttpStatus.BAD_REQUEST);
        }

        Optional<Product> duplicate = productService.findByProductName(trimmedName);
        if (duplicate.isPresent() && !duplicate.get().getProductId().equals(productId)) {
            return new ResponseEntity<>(
                    new Response(false, "Product đã tồn tại trong hệ thống", duplicate.get()),
                    HttpStatus.BAD_REQUEST);
        }

        Optional<Category> optCategory = categoryService.findById(categoryId);
        if (optCategory.isEmpty()) {
            return new ResponseEntity<>(
                    new Response(false, "Không tìm thấy Category", null),
                    HttpStatus.BAD_REQUEST);
        }

        String filename = null;
        if (imageFile != null && !imageFile.isEmpty()) {
            filename = storageService.getSorageFilename(imageFile, UUID.randomUUID().toString());
            if (filename.length() > 200) {
                return new ResponseEntity<>(
                        new Response(false, "Tên tệp hình ảnh không được vượt quá 200 ký tự", null),
                        HttpStatus.BAD_REQUEST);
            }
        }

        Product existing = optProduct.get();
        existing.setProductName(trimmedName);
        existing.setUnitPrice(unitPrice);
        existing.setDiscount(discount);
        existing.setDescription(normalizedDescription);
        existing.setQuantity(quantity);
        existing.setStatus(status);
        existing.setCategory(optCategory.get());
        if (existing.getCreateDate() == null) {
            existing.setCreateDate(new Date());
        }

        if (filename != null) {
            storageService.store(imageFile, filename);
            existing.setImages(filename);
        }

        Product updated = productService.save(existing);
        return new ResponseEntity<>(new Response(true, "Cập nhật Thành công", updated), HttpStatus.OK);
    }

    @DeleteMapping(path = "/deleteProduct")
    public ResponseEntity<Response> deleteProduct(@Validated @RequestParam("productId") Long productId) {
        Optional<Product> optProduct = productService.findById(productId);
        if (optProduct.isEmpty()) {
            return new ResponseEntity<>(
                    new Response(false, "Không tìm thấy Product", null),
                    HttpStatus.BAD_REQUEST);
        }
        Product deleted = optProduct.get();
        productService.delete(deleted);
        return new ResponseEntity<>(new Response(true, "Xóa Thành công", deleted), HttpStatus.OK);
    }
}
