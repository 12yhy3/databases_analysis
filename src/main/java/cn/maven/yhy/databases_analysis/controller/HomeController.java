package cn.maven.yhy.databases_analysis.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class HomeController {
    // GET /
    // 首页接口索引，方便浏览器直接访问根路径时看到当前项目可用接口。
    @GetMapping("/")
    public Map<String, Object> home() {
        return Map.of(
                "application", "databases_analysis",
                "description", "Recipe dataset analysis RESTful API",
                "status", "running",
                "endpoints", List.of(
                        "GET /api/health",
                        "GET /api/datasets",
                        "GET /api/datasets/{id}",
                        "GET /api/datasets/{id}/analysis/summary",
                        "GET /api/datasets/{id}/analysis/cuisines?limit=10",
                        "GET /api/datasets/{id}/analysis/ingredients?limit=10",
                        "GET /api/datasets/{id}/analysis/ingredient-counts",
                        "GET /api/datasets/{id}/analysis/cuisine-ingredient-avg",
                        "GET /api/recipes/{id}"
                )
        );
    }
}
