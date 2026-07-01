package cn.maven.yhy.databases_analysis.service;

import cn.maven.yhy.databases_analysis.dto.CuisineStatResponse;
import cn.maven.yhy.databases_analysis.dto.DatasetDetailResponse;
import cn.maven.yhy.databases_analysis.dto.DatasetSummaryResponse;
import cn.maven.yhy.databases_analysis.dto.IngredientCountStatResponse;
import cn.maven.yhy.databases_analysis.dto.IngredientStatResponse;
import cn.maven.yhy.databases_analysis.dto.RecipeDetailResponse;
import cn.maven.yhy.databases_analysis.entity.DatasetSource;
import cn.maven.yhy.databases_analysis.entity.Recipe;
import cn.maven.yhy.databases_analysis.exception.ResourceNotFoundException;
import cn.maven.yhy.databases_analysis.repository.DatasetRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import cn.maven.yhy.databases_analysis.dto.CuisineIngredientAvgResponse;

import java.util.List;

@Service
public class DatasetAnalysisService {
    private final DatasetRepository datasetRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public DatasetAnalysisService(DatasetRepository datasetRepository) {
        this.datasetRepository = datasetRepository;
    }

    public List<DatasetSource> listDatasets() {
        return datasetRepository.findAllDatasets();
    }

    public DatasetDetailResponse getDatasetDetail(Long datasetId) {
        DatasetSource dataset = getDatasetOrThrow(datasetId);
        return new DatasetDetailResponse(dataset, datasetRepository.getDatasetSummary(dataset));
    }

    public DatasetSummaryResponse getSummary(Long datasetId) {
        return datasetRepository.getDatasetSummary(getDatasetOrThrow(datasetId));
    }

    public List<CuisineStatResponse> getCuisineStats(Long datasetId, int limit) {
        getDatasetOrThrow(datasetId);
        return datasetRepository.findCuisineStats(datasetId, normalizeLimit(limit));
    }

    public List<IngredientStatResponse> getTopIngredients(Long datasetId, int limit) {
        getDatasetOrThrow(datasetId);
        return datasetRepository.findTopIngredients(datasetId, normalizeLimit(limit));
    }

    public List<IngredientCountStatResponse> getIngredientCountDistribution(Long datasetId) {
        getDatasetOrThrow(datasetId);
        return datasetRepository.findIngredientCountDistribution(datasetId);
    }

    /*
     * Student TODO ideas:
     * 1. Average ingredient count by cuisine.
     * 2. Top ingredients for one specified cuisine.
     * 3. Ingredient pair co-occurrence statistics.
     */
    public List<CuisineIngredientAvgResponse> getCuisineIngredientAvg(Long datasetId) {
        getDatasetOrThrow(datasetId);
        return datasetRepository.findCuisineIngredientAverage(datasetId);
    }


    public RecipeDetailResponse getRecipeDetail(Long recipeId) {
        Recipe recipe = datasetRepository.findRecipeById(recipeId)
                .orElseThrow(() -> new ResourceNotFoundException("Recipe not found: " + recipeId));
        try {
            return new RecipeDetailResponse(
                    recipe.id(),
                    recipe.sourceId(),
                    recipe.dataSplit(),
                    recipe.cuisine(),
                    recipe.ingredientCount(),
                    objectMapper.readValue(recipe.rawJson(), Object.class)
            );
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Invalid raw JSON for recipe: " + recipeId, exception);
        }
    }

    private DatasetSource getDatasetOrThrow(Long datasetId) {
        return datasetRepository.findDatasetById(datasetId)
                .orElseThrow(() -> new ResourceNotFoundException("Dataset not found: " + datasetId));
    }

    private int normalizeLimit(int limit) {
        if (limit < 1) {
            return 10;
        }
        return Math.min(limit, 100);
    }
}
