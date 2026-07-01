package cn.maven.yhy.databases_analysis.dto;

public record DatasetSummaryResponse(
        Long datasetId,
        String datasetName,
        Long recipeCount,
        Long cuisineCount,
        Long ingredientCount,
        Double averageIngredientCount,
        Integer minIngredientCount,
        Integer maxIngredientCount
) {
}
