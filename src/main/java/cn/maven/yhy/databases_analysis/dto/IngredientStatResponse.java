package cn.maven.yhy.databases_analysis.dto;

public record IngredientStatResponse(
        Long ingredientId,
        String ingredientName,
        Long usedCount
) {
}
