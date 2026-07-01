package cn.maven.yhy.databases_analysis.controller;

import cn.maven.yhy.databases_analysis.dto.CuisineIngredientAvgResponse;
import cn.maven.yhy.databases_analysis.dto.CuisineStatResponse;
import cn.maven.yhy.databases_analysis.dto.DatasetDetailResponse;
import cn.maven.yhy.databases_analysis.dto.DatasetSummaryResponse;
import cn.maven.yhy.databases_analysis.dto.IngredientCountStatResponse;
import cn.maven.yhy.databases_analysis.dto.IngredientStatResponse;
import cn.maven.yhy.databases_analysis.entity.DatasetSource;
import cn.maven.yhy.databases_analysis.service.DatasetAnalysisService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/datasets")
public class DatasetController {
    private final DatasetAnalysisService datasetAnalysisService;

    public DatasetController(DatasetAnalysisService datasetAnalysisService) {
        this.datasetAnalysisService = datasetAnalysisService;
    }


    @GetMapping
    public List<DatasetSource> listDatasets() {
        return datasetAnalysisService.listDatasets();
    }


    @GetMapping("/{id}")
    public DatasetDetailResponse getDataset(@PathVariable Long id) {
        return datasetAnalysisService.getDatasetDetail(id);
    }


    @GetMapping("/{id}/analysis/summary")
    public DatasetSummaryResponse getSummary(@PathVariable Long id) {
        return datasetAnalysisService.getSummary(id);
    }


    @GetMapping("/{id}/analysis/cuisines")
    public List<CuisineStatResponse> getCuisineStats(
            @PathVariable Long id,
            @RequestParam(defaultValue = "10") int limit
    ) {
        return datasetAnalysisService.getCuisineStats(id, limit);
    }


    @GetMapping("/{id}/analysis/cuisine-ingredient-avg")
    public List<CuisineIngredientAvgResponse> getCuisineIngredientAverage(@PathVariable Long id) {
        return datasetAnalysisService.getCuisineIngredientAvg(id);
    }


    @GetMapping("/{id}/analysis/ingredients")
    public List<IngredientStatResponse> getTopIngredients(
            @PathVariable Long id,
            @RequestParam(defaultValue = "10") int limit
    ) {
        return datasetAnalysisService.getTopIngredients(id, limit);
    }

    @GetMapping("/{id}/analysis/ingredient-counts")
    public List<IngredientCountStatResponse> getIngredientCountDistribution(@PathVariable Long id) {
        return datasetAnalysisService.getIngredientCountDistribution(id);
    }
}
