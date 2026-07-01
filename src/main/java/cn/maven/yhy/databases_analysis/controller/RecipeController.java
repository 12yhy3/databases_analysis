package cn.maven.yhy.databases_analysis.controller;

import cn.maven.yhy.databases_analysis.dto.RecipeDetailResponse;
import cn.maven.yhy.databases_analysis.service.DatasetAnalysisService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recipes")
public class RecipeController {
    private final DatasetAnalysisService datasetAnalysisService;

    public RecipeController(DatasetAnalysisService datasetAnalysisService) {
        this.datasetAnalysisService = datasetAnalysisService;
    }

    // GET /api/recipes/{id}
    // {id} 是原始 JSON 数据中的菜谱 id，不是数据库自增 id。
    @GetMapping("/{id}")
    public RecipeDetailResponse getRecipe(@PathVariable Long id) {
        return datasetAnalysisService.getRecipeDetail(id);
    }
}
