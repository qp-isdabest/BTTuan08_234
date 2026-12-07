package vn.iotstar;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ProductApiAndImageIntegrationTest {

    @TempDir
    static Path tempUploadsDir;

    @DynamicPropertySource
    static void overrideProperties(DynamicPropertyRegistry registry) {
        registry.add("storage.location", () -> tempUploadsDir.toAbsolutePath().toString());
        registry.add("spring.datasource.url",
                () -> "jdbc:h2:mem:m2_integration_test;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE;MODE=MSSQLServer");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private static byte[] createSamplePng(int rgbColor) throws IOException {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                img.setRGB(x, y, rgbColor);
            }
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        return baos.toByteArray();
    }

    @Test
    @Order(1)
    void seededCategoriesAndProductsExistWithValidImagesAndNoRecursion() throws Exception {
        MvcResult catResult = mockMvc.perform(get("/api/category"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.body.length()").value(3))
                .andExpect(jsonPath("$.body[0].products").doesNotExist())
                .andReturn();

        JsonNode categories = objectMapper.readTree(catResult.getResponse().getContentAsString()).path("body");
        for (JsonNode cat : categories) {
            String icon = cat.path("icon").asText();
            assertThat(icon).isNotBlank();
            mockMvc.perform(get("/admin/categories/images/" + icon))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.IMAGE_PNG))
                    .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + icon + "\""));
        }

        MvcResult prodResult = mockMvc.perform(get("/api/product"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.body.length()").value(6))
                .andExpect(jsonPath("$.body[0].category.categoryId").exists())
                .andExpect(jsonPath("$.body[0].category.categoryName").isNotEmpty())
                .andExpect(jsonPath("$.body[0].category.products").doesNotExist())
                .andReturn();

        JsonNode products = objectMapper.readTree(prodResult.getResponse().getContentAsString()).path("body");
        for (JsonNode prod : products) {
            assertThat(prod.path("productName").asText()).isNotBlank();
            assertThat(prod.path("unitPrice").asDouble()).isGreaterThan(0);
            assertThat(prod.path("quantity").asInt()).isGreaterThanOrEqualTo(0);
            assertThat(prod.path("discount").asDouble()).isGreaterThanOrEqualTo(0);
            assertThat(prod.path("description").isNull()).isFalse();
            assertThat(prod.path("createDate").asText()).isNotBlank();
            assertThat(prod.path("category").path("categoryId").asLong()).isGreaterThan(0);

            String image = prod.path("images").asText();
            assertThat(image).isNotBlank();
            mockMvc.perform(get("/admin/products/images/" + image))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.IMAGE_PNG))
                    .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + image + "\""));
        }
    }

    @Test
    @Order(2)
    void productCrudLifecycleAndValidation() throws Exception {
        MvcResult catResult = mockMvc.perform(get("/api/category"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode categories = objectMapper.readTree(catResult.getResponse().getContentAsString()).path("body");
        long firstCatId = categories.get(0).path("categoryId").asLong();
        long secondCatId = categories.get(1).path("categoryId").asLong();

        byte[] firstPng = createSamplePng(0xFF0000);
        MockMultipartFile imageFile = new MockMultipartFile("imageFile", "shirt.png", "image/png", firstPng);

        MvcResult addResult = mockMvc.perform(multipart(HttpMethod.POST, "/api/product/addProduct")
                        .file(imageFile)
                        .param("productName", "Áo Thun Test M2")
                        .param("unitPrice", "199000")
                        .param("discount", "10")
                        .param("description", "Mô tả test M2")
                        .param("categoryId", String.valueOf(firstCatId))
                        .param("quantity", "25")
                        .param("status", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.body.productName").value("Áo Thun Test M2"))
                .andExpect(jsonPath("$.body.category.categoryId").value(firstCatId))
                .andExpect(jsonPath("$.body.category.products").doesNotExist())
                .andReturn();

        JsonNode addedBody = objectMapper.readTree(addResult.getResponse().getContentAsString()).path("body");
        long createdId = addedBody.path("productId").asLong();
        String storedImage = addedBody.path("images").asText();
        String originalCreateDate = addedBody.path("createDate").asText();
        assertThat(storedImage).startsWith("p").endsWith(".png");
        assertThat(originalCreateDate).isNotBlank();

        // Image served with exact uploaded bytes
        MvcResult imgResult = mockMvc.perform(get("/admin/products/images/" + storedImage))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.IMAGE_PNG))
                .andReturn();
        assertThat(imgResult.getResponse().getContentAsByteArray()).isEqualTo(firstPng);

        // getProduct 200 and 404
        mockMvc.perform(post("/api/product/getProduct").param("id", String.valueOf(createdId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.body.productId").value(createdId))
                .andExpect(jsonPath("$.body.category.categoryId").value(firstCatId))
                .andExpect(jsonPath("$.body.category.products").doesNotExist());

        mockMvc.perform(post("/api/product/getProduct").param("id", "999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(false));

        // Add with omitted imageFile & omitted optional defaults
        MvcResult minimalAdd = mockMvc.perform(multipart(HttpMethod.POST, "/api/product/addProduct")
                        .param("productName", "Sản Phẩm Tối Giản M2")
                        .param("unitPrice", "50000")
                        .param("categoryId", String.valueOf(firstCatId))
                        .param("quantity", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.body.discount").value(0.0))
                .andExpect(jsonPath("$.body.description").value(""))
                .andExpect(jsonPath("$.body.status").value(1))
                .andReturn();
        long minimalId = objectMapper.readTree(minimalAdd.getResponse().getContentAsString())
                .path("body").path("productId").asLong();

        // Duplicate productName -> 400
        mockMvc.perform(multipart(HttpMethod.POST, "/api/product/addProduct")
                        .param("productName", "Áo Thun Test M2")
                        .param("unitPrice", "100000")
                        .param("categoryId", String.valueOf(firstCatId))
                        .param("quantity", "10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false));

        // Blank productName -> 400
        mockMvc.perform(multipart(HttpMethod.POST, "/api/product/addProduct")
                        .param("productName", "   ")
                        .param("unitPrice", "100000")
                        .param("categoryId", String.valueOf(firstCatId))
                        .param("quantity", "10"))
                .andExpect(status().isBadRequest());

        // Negative values -> 400
        mockMvc.perform(multipart(HttpMethod.POST, "/api/product/addProduct")
                        .param("productName", "Negative Test")
                        .param("unitPrice", "-1")
                        .param("categoryId", String.valueOf(firstCatId))
                        .param("quantity", "10"))
                .andExpect(status().isBadRequest());

        // Missing category -> 400
        mockMvc.perform(multipart(HttpMethod.POST, "/api/product/addProduct")
                        .param("productName", "No Cat Test")
                        .param("unitPrice", "10000")
                        .param("categoryId", "999999")
                        .param("quantity", "10"))
                .andExpect(status().isBadRequest());

        // PUT update without imageFile preserves images and createDate
        MockMultipartFile emptyFile = new MockMultipartFile("imageFile", "", "application/octet-stream", new byte[0]);
        mockMvc.perform(multipart(HttpMethod.PUT, "/api/product/updateProduct")
                        .file(emptyFile)
                        .param("productId", String.valueOf(createdId))
                        .param("productName", "Áo Thun Test M2")
                        .param("unitPrice", "250000")
                        .param("discount", "20")
                        .param("description", "Cập nhật không đổi ảnh")
                        .param("categoryId", String.valueOf(secondCatId))
                        .param("quantity", "30")
                        .param("status", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.body.images").value(storedImage))
                .andExpect(jsonPath("$.body.createDate").value(originalCreateDate))
                .andExpect(jsonPath("$.body.unitPrice").value(250000.0))
                .andExpect(jsonPath("$.body.category.categoryId").value(secondCatId));

        // PUT update with colliding productName -> 400
        mockMvc.perform(multipart(HttpMethod.PUT, "/api/product/updateProduct")
                        .param("productId", String.valueOf(createdId))
                        .param("productName", "Sản Phẩm Tối Giản M2")
                        .param("unitPrice", "250000")
                        .param("categoryId", String.valueOf(secondCatId))
                        .param("quantity", "30"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false));

        // PUT update with new imageFile replaces images while preserving createDate
        byte[] secondPng = createSamplePng(0x00FF00);
        MockMultipartFile newImageFile = new MockMultipartFile("imageFile", "updated.png", "image/png", secondPng);
        MvcResult updatedWithImage = mockMvc.perform(multipart(HttpMethod.PUT, "/api/product/updateProduct")
                        .file(newImageFile)
                        .param("productId", String.valueOf(createdId))
                        .param("productName", "Áo Thun Test M2 Đã Sửa")
                        .param("unitPrice", "275000")
                        .param("categoryId", String.valueOf(secondCatId))
                        .param("quantity", "15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.body.createDate").value(originalCreateDate))
                .andReturn();

        String replacedImage = objectMapper.readTree(updatedWithImage.getResponse().getContentAsString())
                .path("body").path("images").asText();
        assertThat(replacedImage).isNotEqualTo(storedImage);

        MvcResult newImgResult = mockMvc.perform(get("/admin/products/images/" + replacedImage))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(newImgResult.getResponse().getContentAsByteArray()).isEqualTo(secondPng);

        // Delete both created products and verify 404 on getProduct
        mockMvc.perform(delete("/api/product/deleteProduct").param("productId", String.valueOf(createdId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true));
        mockMvc.perform(delete("/api/product/deleteProduct").param("productId", String.valueOf(minimalId)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/product/getProduct").param("id", String.valueOf(createdId)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/product/deleteProduct").param("productId", "999999"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Order(3)
    void categoryCrudPreservedAndIconsServable() throws Exception {
        byte[] iconBytes = createSamplePng(0x0000FF);
        MockMultipartFile iconFile = new MockMultipartFile("icon", "cat.png", "image/png", iconBytes);

        MvcResult addRes = mockMvc.perform(multipart(HttpMethod.POST, "/api/category/addCategory")
                        .file(iconFile)
                        .param("categoryName", "Phụ Kiện Test M2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.body.products").doesNotExist())
                .andReturn();

        JsonNode addedCat = objectMapper.readTree(addRes.getResponse().getContentAsString()).path("body");
        long catId = addedCat.path("categoryId").asLong();
        String iconName = addedCat.path("icon").asText();

        mockMvc.perform(get("/admin/categories/images/" + iconName))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.IMAGE_PNG))
                .andExpect(content().bytes(iconBytes));

        // Duplicate name -> 400
        mockMvc.perform(multipart(HttpMethod.POST, "/api/category/addCategory")
                        .param("categoryName", "Phụ Kiện Test M2"))
                .andExpect(status().isBadRequest());

        // Update without icon preserves existing icon
        mockMvc.perform(multipart(HttpMethod.PUT, "/api/category/updateCategory")
                        .param("categoryId", String.valueOf(catId))
                        .param("categoryName", "Phụ Kiện Test M2 Updated"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.body.icon").value(iconName))
                .andExpect(jsonPath("$.body.categoryName").value("Phụ Kiện Test M2 Updated"));

        // getCategory 200 and deleteCategory 200
        mockMvc.perform(post("/api/category/getCategory").param("id", String.valueOf(catId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.body.categoryId").value(catId));

        mockMvc.perform(delete("/api/category/deleteCategory").param("categoryId", String.valueOf(catId)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/category/getCategory").param("id", String.valueOf(catId)))
                .andExpect(status().isNotFound());
    }

    @Test
    @Order(4)
    void imageControllerRejectsMissingFilesAndTraversal() throws Exception {
        mockMvc.perform(get("/admin/categories/images/missing-file.png"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/admin/products/images/missing-file.png"))
                .andExpect(status().isNotFound());

        int status1 = mockMvc.perform(get("/admin/products/images/..%2Fpom.xml"))
                .andReturn().getResponse().getStatus();
        assertThat(status1).isIn(400, 404);

        int status2 = mockMvc.perform(get("/admin/categories/images/..%5Capplication.properties"))
                .andReturn().getResponse().getStatus();
        assertThat(status2).isIn(400, 404);

        mockMvc.perform(get("/admin/products/images/bad:name.png"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/admin/products/images/bad*name.png"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/admin/products/images/bad%3Fname.png"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/admin/categories/images/bad:name.png"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/admin/categories/images/bad*name.png"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/admin/categories/images/bad%3Fname.png"))
                .andExpect(status().isNotFound());
    }

    @Test
    @Order(5)
    void openApiDocsDocumentsBothCategoryAndProductEndpoints() throws Exception {
        MvcResult result = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();

        JsonNode paths = objectMapper.readTree(result.getResponse().getContentAsString()).path("paths");
        assertThat(paths.has("/api/category")).isTrue();
        assertThat(paths.has("/api/category/getCategory")).isTrue();
        assertThat(paths.has("/api/category/addCategory")).isTrue();
        assertThat(paths.has("/api/category/updateCategory")).isTrue();
        assertThat(paths.has("/api/category/deleteCategory")).isTrue();

        assertThat(paths.has("/api/product")).isTrue();
        assertThat(paths.has("/api/product/getProduct")).isTrue();
        assertThat(paths.has("/api/product/addProduct")).isTrue();
        assertThat(paths.has("/api/product/updateProduct")).isTrue();
        assertThat(paths.has("/api/product/deleteProduct")).isTrue();
    }

    @Test
    @Order(6)
    void productApiRejectsOversizedStringsNonFiniteNumbersAndLongImageFilenamesWithoutOrphaningFiles() throws Exception {
        MvcResult catResult = mockMvc.perform(get("/api/category"))
                .andExpect(status().isOk())
                .andReturn();
        long catId = objectMapper.readTree(catResult.getResponse().getContentAsString())
                .path("body").get(0).path("categoryId").asLong();

        MvcResult baseAdd = mockMvc.perform(multipart(HttpMethod.POST, "/api/product/addProduct")
                        .param("productName", "Boundary Base Product M2")
                        .param("unitPrice", "10000")
                        .param("categoryId", String.valueOf(catId))
                        .param("quantity", "5"))
                .andExpect(status().isOk())
                .andReturn();
        long baseProductId = objectMapper.readTree(baseAdd.getResponse().getContentAsString())
                .path("body").path("productId").asLong();

        Set<Path> filesBefore;
        try (Stream<Path> stream = Files.list(tempUploadsDir)) {
            filesBefore = stream.collect(Collectors.toSet());
        }

        String name501 = "N".repeat(501);
        String desc501 = "D".repeat(501);
        String longFilename = "img." + "a".repeat(180);
        MockMultipartFile longNameFile = new MockMultipartFile(
                "imageFile", longFilename, "image/png", createSamplePng(0x123456));

        try {
            // POST /api/product/addProduct boundary checks
            mockMvc.perform(multipart(HttpMethod.POST, "/api/product/addProduct")
                            .param("productName", name501)
                            .param("unitPrice", "10000")
                            .param("categoryId", String.valueOf(catId))
                            .param("quantity", "1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(false));

            mockMvc.perform(multipart(HttpMethod.POST, "/api/product/addProduct")
                            .param("productName", "Valid Name Desc501 Add")
                            .param("description", desc501)
                            .param("unitPrice", "10000")
                            .param("categoryId", String.valueOf(catId))
                            .param("quantity", "1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(false));

            mockMvc.perform(multipart(HttpMethod.POST, "/api/product/addProduct")
                            .param("productName", "Valid Name NaN Price Add")
                            .param("unitPrice", "NaN")
                            .param("categoryId", String.valueOf(catId))
                            .param("quantity", "1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(false));

            mockMvc.perform(multipart(HttpMethod.POST, "/api/product/addProduct")
                            .param("productName", "Valid Name Inf Price Add")
                            .param("unitPrice", "Infinity")
                            .param("categoryId", String.valueOf(catId))
                            .param("quantity", "1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(false));

            mockMvc.perform(multipart(HttpMethod.POST, "/api/product/addProduct")
                            .param("productName", "Valid Name NaN Discount Add")
                            .param("unitPrice", "10000")
                            .param("discount", "NaN")
                            .param("categoryId", String.valueOf(catId))
                            .param("quantity", "1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(false));

            mockMvc.perform(multipart(HttpMethod.POST, "/api/product/addProduct")
                            .file(longNameFile)
                            .param("productName", "Valid Name Long Img Add")
                            .param("unitPrice", "10000")
                            .param("categoryId", String.valueOf(catId))
                            .param("quantity", "1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(false));

            // PUT /api/product/updateProduct boundary checks
            mockMvc.perform(multipart(HttpMethod.PUT, "/api/product/updateProduct")
                            .param("productId", String.valueOf(baseProductId))
                            .param("productName", name501)
                            .param("unitPrice", "10000")
                            .param("categoryId", String.valueOf(catId))
                            .param("quantity", "1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(false));

            mockMvc.perform(multipart(HttpMethod.PUT, "/api/product/updateProduct")
                            .param("productId", String.valueOf(baseProductId))
                            .param("productName", "Boundary Base Product M2")
                            .param("description", desc501)
                            .param("unitPrice", "10000")
                            .param("categoryId", String.valueOf(catId))
                            .param("quantity", "1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(false));

            mockMvc.perform(multipart(HttpMethod.PUT, "/api/product/updateProduct")
                            .param("productId", String.valueOf(baseProductId))
                            .param("productName", "Boundary Base Product M2")
                            .param("unitPrice", "NaN")
                            .param("categoryId", String.valueOf(catId))
                            .param("quantity", "1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(false));

            mockMvc.perform(multipart(HttpMethod.PUT, "/api/product/updateProduct")
                            .param("productId", String.valueOf(baseProductId))
                            .param("productName", "Boundary Base Product M2")
                            .param("unitPrice", "Infinity")
                            .param("categoryId", String.valueOf(catId))
                            .param("quantity", "1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(false));

            mockMvc.perform(multipart(HttpMethod.PUT, "/api/product/updateProduct")
                            .param("productId", String.valueOf(baseProductId))
                            .param("productName", "Boundary Base Product M2")
                            .param("unitPrice", "10000")
                            .param("discount", "NaN")
                            .param("categoryId", String.valueOf(catId))
                            .param("quantity", "1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(false));

            mockMvc.perform(multipart(HttpMethod.PUT, "/api/product/updateProduct")
                            .file(longNameFile)
                            .param("productId", String.valueOf(baseProductId))
                            .param("productName", "Boundary Base Product M2")
                            .param("unitPrice", "10000")
                            .param("categoryId", String.valueOf(catId))
                            .param("quantity", "1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(false));

            Set<Path> filesAfter;
            try (Stream<Path> stream = Files.list(tempUploadsDir)) {
                filesAfter = stream.collect(Collectors.toSet());
            }
            assertThat(filesAfter).isEqualTo(filesBefore);
        } finally {
            mockMvc.perform(delete("/api/product/deleteProduct")
                            .param("productId", String.valueOf(baseProductId)))
                    .andExpect(status().isOk());
        }
    }
}
