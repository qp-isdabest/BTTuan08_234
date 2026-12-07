package vn.iotstar.controller.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ViewController {

    @GetMapping("/")
    public String home() {
        return "redirect:/admin/categories";
    }

    @GetMapping("/admin/categories")
    public String categoriesPage() {
        return "admin/categories";
    }

    @GetMapping("/admin/products")
    public String productsPage() {
        return "admin/products";
    }
}
