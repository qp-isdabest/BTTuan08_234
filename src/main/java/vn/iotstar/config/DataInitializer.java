package vn.iotstar.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.iotstar.entity.Category;
import vn.iotstar.repository.CategoryRepository;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner seedCategories(CategoryRepository categoryRepository) {
        return args -> {
            if (categoryRepository.count() == 0) {
                Category c1 = new Category();
                c1.setCategoryName("Quần Áo Nam");
                categoryRepository.save(c1);

                Category c2 = new Category();
                c2.setCategoryName("Quần Áo Nữ");
                categoryRepository.save(c2);

                Category c3 = new Category();
                c3.setCategoryName("Quần Áo Trẻ Em");
                categoryRepository.save(c3);
            }
        };
    }
}
