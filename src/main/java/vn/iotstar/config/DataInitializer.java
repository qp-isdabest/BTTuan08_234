package vn.iotstar.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.iotstar.entity.Category;
import vn.iotstar.entity.Product;
import vn.iotstar.repository.CategoryRepository;
import vn.iotstar.repository.ProductRepository;
import vn.iotstar.service.IStorageService;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Date;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner seedData(CategoryRepository categoryRepository,
                               ProductRepository productRepository,
                               IStorageService storageService) {
        return args -> {
            storageService.init();

            if (categoryRepository.count() == 0) {
                Category c1 = new Category();
                c1.setCategoryName("Quần Áo Nam");
                c1.setIcon("seed-cat-nam.png");
                categoryRepository.save(c1);

                Category c2 = new Category();
                c2.setCategoryName("Quần Áo Nữ");
                c2.setIcon("seed-cat-nu.png");
                categoryRepository.save(c2);

                Category c3 = new Category();
                c3.setCategoryName("Quần Áo Trẻ Em");
                c3.setIcon("seed-cat-tre-em.png");
                categoryRepository.save(c3);
            }

            Category nam = backfillCategoryIcon(categoryRepository, storageService, "Quần Áo Nam", "seed-cat-nam.png", 0x2563EB);
            Category nu = backfillCategoryIcon(categoryRepository, storageService, "Quần Áo Nữ", "seed-cat-nu.png", 0xDB2777);
            Category treEm = backfillCategoryIcon(categoryRepository, storageService, "Quần Áo Trẻ Em", "seed-cat-tre-em.png", 0x16A34A);

            if (productRepository.count() == 0) {
                long now = System.currentTimeMillis();

                saveSeedProduct(productRepository, storageService,
                        "Áo Sơ Mi Nam Oxford", 50, 350000.0, 10.0,
                        "Áo sơ mi nam vải Oxford thoáng mát, phom dáng hiện đại.",
                        new Date(now - 5000L), (short) 1, nam, "seed-prod-1.png", 0x1D4ED8);

                saveSeedProduct(productRepository, storageService,
                        "Quần Jeans Nam Slim Fit", 40, 480000.0, 5.0,
                        "Quần jeans nam co giãn nhẹ, bền màu, dễ phối đồ.",
                        new Date(now - 4000L), (short) 1, nam, "seed-prod-2.png", 0x1E3A8A);

                saveSeedProduct(productRepository, storageService,
                        "Váy Đầm Nữ Công Sở", 35, 520000.0, 15.0,
                        "Váy đầm nữ thanh lịch phù hợp môi trường công sở.",
                        new Date(now - 3000L), (short) 1, nu, "seed-prod-3.png", 0xBE185D);

                saveSeedProduct(productRepository, storageService,
                        "Áo Kiểu Nữ Tay Bồng", 60, 290000.0, 0.0,
                        "Áo kiểu nữ chất liệu voan mềm mại, thiết kế tay bồng.",
                        new Date(now - 2000L), (short) 1, nu, "seed-prod-4.png", 0x9D174D);

                saveSeedProduct(productRepository, storageService,
                        "Bộ Đồ Cotton Trẻ Em", 80, 195000.0, 5.0,
                        "Bộ quần áo cotton 100% thấm hút mồ hôi cho bé.",
                        new Date(now - 1000L), (short) 1, treEm, "seed-prod-5.png", 0x15803D);

                saveSeedProduct(productRepository, storageService,
                        "Áo Khoác Gió Trẻ Em", 45, 260000.0, 10.0,
                        "Áo khoác gió nhẹ chống nắng và cản gió cho trẻ em.",
                        new Date(now), (short) 1, treEm, "seed-prod-6.png", 0x047857);
            }
        };
    }

    private Category backfillCategoryIcon(CategoryRepository categoryRepository,
                                          IStorageService storageService,
                                          String categoryName,
                                          String defaultIcon,
                                          int rgbColor) throws IOException {
        Category category = categoryRepository.findByCategoryName(categoryName).orElse(null);
        if (category == null) {
            return null;
        }
        if (category.getIcon() == null || category.getIcon().isBlank()) {
            category.setIcon(defaultIcon);
            category = categoryRepository.save(category);
        }
        ensurePlaceholderPng(storageService.load(category.getIcon()), rgbColor);
        return category;
    }

    private void saveSeedProduct(ProductRepository productRepository,
                                 IStorageService storageService,
                                 String name,
                                 int quantity,
                                 double unitPrice,
                                 double discount,
                                 String description,
                                 Date createDate,
                                 short status,
                                 Category category,
                                 String imageFilename,
                                 int rgbColor) throws IOException {
        if (category == null) {
            return;
        }
        Product product = new Product();
        product.setProductName(name);
        product.setQuantity(quantity);
        product.setUnitPrice(unitPrice);
        product.setDiscount(discount);
        product.setDescription(description);
        product.setCreateDate(createDate);
        product.setStatus(status);
        product.setCategory(category);
        product.setImages(imageFilename);
        productRepository.save(product);
        ensurePlaceholderPng(storageService.load(imageFilename), rgbColor);
    }

    private void ensurePlaceholderPng(Path target, int rgbColor) throws IOException {
        if (Files.exists(target)) {
            return;
        }
        if (target.getParent() != null) {
            Files.createDirectories(target.getParent());
        }
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        int borderColor = 0xFFFFFF;
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                boolean isBorder = x < 4 || x >= 60 || y < 4 || y >= 60;
                image.setRGB(x, y, isBorder ? borderColor : rgbColor);
            }
        }
        ImageIO.write(image, "png", target.toFile());
    }
}
